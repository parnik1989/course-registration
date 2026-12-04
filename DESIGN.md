# Course registration design

## Problem and scope

The assessment asks for enrollment, dropping, and FIFO waitlist promotion for one course offering. We interpreted “course is full” to mean that all enrollment seats are occupied. Eligible students then join the waitlist once. A drop frees one seat for the earliest waiting student who still meets the prerequisites.

The assessed flow can be demonstrated end to end with `DEMO201`, a seeded course with two seats and a `CS101` prerequisite. The project already had course creation and lookup when we reviewed it against the assessment. The same registration rules apply independently to each course. Swagger UI and Docker/GHCR packaging also belong to the existing project. The feature has no cross-course registration rules, identity integration, payments, term management, or dedicated frontend.

## Architecture

One Spring Boot 3 service handles HTTP requests and owns the state. Enrollment, capacity, and promotion change together, so keeping them in one process lets the service update them under one lock. Spring MVC handles request mapping, Bean Validation checks input, and controller advice maps application errors to HTTP responses.

Java 21 is the configured toolchain. Records make the data passed between layers explicit, and Java 21 provides `LinkedHashMap.firstEntry()` for reading the queue head. The Gradle 8.13 wrapper gives developers and CI the same build and test commands. In-memory storage keeps the assessment runnable without provisioning a database.

![Architecture diagram showing the controller, service, validator, and repository layers](docs/diagrams/architecture.png)

<details>
<summary>Mermaid source</summary>

```mermaid
flowchart TD
    Client["HTTP client or Swagger UI"] --> Controller["Controllers and request DTOs"]
    Controller --> Service["CourseService and EnrollmentService"]
    Service --> Validator["CourseValidator and EligibilityValidator"]
    Service --> Repository["Course and student repositories"]
    Repository --> State["CourseEnrollments and student records in memory"]
    Controller -. exceptions .-> Advice["CourseExceptionHandler"]
```

</details>

Controllers bind input and return DTOs. Spring validates enrollment request fields, while `CourseService` calls `CourseValidator` for course creation. `EnrollmentService` owns the registration rules and calls `EligibilityValidator` for prerequisite checks. Repositories own the collections and provide course snapshots. At startup, configuration loads [courses.yml](src/main/resources/courses.yml) through `CourseService` and stores [students.yml](src/main/resources/students.yml) records in the student repository.

## Data models and storage

| Record | Contents and role |
| --- | --- |
| `Course` | Generated UUID, code, name, total strength, prerequisite course codes, and snapshot counts for enrolled and waitlisted students. Available seats are total strength minus enrolled count. Status is `OPEN` when a seat is available and `WAITLISTING` when all seats are occupied. |
| `Student` | String ID, name, and an immutable set of completed course codes. Set membership lets eligibility check each prerequisite directly. |
| `Enrollment` | Student ID, course UUID, current status, and a rejection reason when applicable. The service looks up student details separately. |

| Collection | Why it fits |
| --- | --- |
| `LinkedHashMap<UUID, CourseEnrollments>` in `InMemoryCourseRepository` | Looks up a course by UUID and lists courses in insertion order. Course creation checks the normalized code for uniqueness and inserts under the repository lock. |
| `HashMap<String, Enrollment>` for enrolled and inactive records | Looks up a student by ID where ordering is irrelevant. The inactive map holds `REJECTED` and `DROPPED` records. |
| `LinkedHashMap<String, Enrollment>` for the waitlist | Keeps insertion order and allows lookup or removal by student ID. The head is the earliest queued student. Position is computed by iteration and starts at 1. |
| `ConcurrentHashMap<String, Student>` in `InMemoryStudentRepository` | Allows safe student lookup and whole-record replacement across requests working on different courses. Student records are immutable. |

`CourseEnrollments.save` removes the student's previous entry from all three maps before writing the new state. Each student therefore has at most one current record per course. The enrolled and waitlist map sizes supply the counts in every course snapshot.

## HTTP API

| Method and route | Input | Success |
| --- | --- | --- |
| `POST /createCourse` | JSON with `courseCode`, `courseName`, positive `totalStrength`, and optional `prerequisiteCourseCodes` | `201 Created` with the course and a `Location` header pointing to its lookup URL. |
| `GET /getCourses` | Optional UUID query parameter `courseId` | `200 OK` with all courses as an array, or one course object when an ID is supplied. Includes `availableSeats`, `waitlistedCount`, and course status. |
| `POST /enrollStudent` | JSON with `studentId` and `courseId` | `200 OK` with an `ENROLLED`, `WAITLISTED`, or `REJECTED` decision. |
| `DELETE /enrollStudent` | Query parameters `studentId` and `courseId` | `200 OK` with the departing student's `DROPPED` status. Any promotion completes before the response. |
| `GET /studentStatus` | Query parameters `studentId` and `courseId` | `200 OK` with student details, current eligibility, missing prerequisites, enrollment status, and applicable rejection reason or waitlist position. Enrollment status is null before a first attempt. |

Malformed input returns `400`, unknown IDs return `404`, and conflicting operations return `409`. Conflicts include duplicate course codes, enrollment requests from students who are already enrolled or waiting, and drop requests from students who are no longer enrolled. Prerequisite failure is a recorded `REJECTED` decision with a reason.

## Eligibility and status transitions

A student is eligible when their completed-course set contains every prerequisite code. A course with no prerequisites is open to any known student with respect to eligibility. Course creation trims and uppercases course and prerequisite codes. The eligibility check compares strings exactly, so completed codes in the seed file use the same format.

![Enrollment state transitions between enrolled, waitlisted, rejected, and dropped](docs/diagrams/enrollment-states.png)

<details>
<summary>Mermaid source</summary>

```mermaid
stateDiagram-v2
    state "No record" as NoRecord
    [*] --> NoRecord
    NoRecord --> ENROLLED: Eligible and seat available
    NoRecord --> WAITLISTED: Eligible and seats occupied
    NoRecord --> REJECTED: Missing prerequisite
    ENROLLED --> DROPPED: Drop
    WAITLISTED --> ENROLLED: Earliest eligible candidate promoted
    WAITLISTED --> REJECTED: Missing prerequisite at promotion
    REJECTED --> ENROLLED: Eligible retry with seat available
    REJECTED --> WAITLISTED: Eligible retry with seats occupied
    REJECTED --> REJECTED: Retry still missing prerequisite
    DROPPED --> ENROLLED: Eligible retry with seat available
    DROPPED --> WAITLISTED: Eligible retry with seats occupied
    DROPPED --> REJECTED: Retry missing prerequisite
```

</details>

On a valid drop, the service records `DROPPED` and reads the head of the queue. It fetches the candidate's current student record and rechecks prerequisites. If eligibility fails, it moves the candidate to `REJECTED` with the missing prerequisites and checks the next entry. The first eligible candidate takes the seat. If the queue empties, the seat stays open. A rejected student can retry later and joins at the tail if eligible and all seats are occupied.

## Concurrency and invariants

`EnrollmentService` locks the course's `CourseEnrollments` object across duplicate detection, the eligibility and capacity checks, writes, and response construction. A drop holds that same lock through promotion. Course snapshot reads use the same monitor, so a concurrent enrollment cannot take the freed seat between a drop and its promotion, and a reader cannot observe that intermediate state. Enrolled count stays at or below course strength, and a promotion consumes exactly the seat freed by a drop.

The lock is per course because a request changes registration state for one course and there are no cross-course transactions. The course repository has a separate short lock for catalog lookups and insertion. When listing courses, it copies the course references under the repository lock, releases it, and snapshots each course independently. The list therefore gives consistent counts per course without promising a single point-in-time view of every course.

## Design changes

- **Uncapped waitlist.** The first implementation limited the waitlist to 50% of course strength and rejected eligible students after that limit. The assessment calls for eligible learners to join when the seats are full and specifies no queue cap. The service now always queues eligible learners when seats are occupied, and the API replaced `waitlistCapacity` and `availableWaitlistSpots` with `waitlistedCount`. `FULL` was removed.
- **Reject candidates who no longer qualify.** The assessment leaves the handling of ineligible waitlist candidates to the implementation. Moving them to `REJECTED` makes the reason visible, removes the stale queue position, and lets promotion continue. An eligible retry can enter the queue again at the tail.
- **Seed a complete example.** `DEMO201` and the default students let a reviewer fill both seats, queue two students in order, demonstrate a prerequisite rejection, and observe promotion without creating records first. See the [Swagger walkthrough](README.md#clone-build-and-run).

## Acceptance criteria and evidence

| Criterion | Implementation | Test evidence |
| --- | --- | --- |
| 1. Eligible student enrolls when a seat is available | `EnrollmentService.enroll`, `EligibilityValidator.missingPrerequisites`, `Course.availableSeats` | `EnrollmentControllerTest.enrollsWaitlistsRejectsAndPromotesThroughHttp` |
| 2. At capacity, eligible students waitlist once | `EnrollmentService.enroll` checks existing active status before inserting into the keyed queue | `EnrollmentServiceTest.preservesFifoOrderWhenDuplicateIsRejected`, `simultaneousEnrollmentOfSameStudentCreatesOneEntry` |
| 3. A drop promotes the earliest eligible waiting student | `EnrollmentService.drop` and `promoteNextEligible` read and process the FIFO head under the course lock | `EnrollmentControllerTest.enrollsWaitlistsRejectsAndPromotesThroughHttp`, `EnrollmentServiceTest.concurrentDropAndNewEnrollmentPromoteEarliestEligibleWaitlistedStudent` |
| 4. Ineligible students do not enroll or promote | The validator runs on enrollment and promotion. An ineligible queue entry moves to `REJECTED`. | `EnrollmentControllerTest.validatesIdentifiersAndReportsMissingPrerequisites`, `EnrollmentServiceTest.skipsIneligibleHeadAndPromotesNextEligibleStudent` |
| 5. Invalid requests and duplicate drops preserve state | Spring request validation, the drop status check, and `CourseExceptionHandler` return errors before changing registration state | `EnrollmentControllerTest.invalidAndRepeatedDropsPreserveCapacityAndWaitlist` |
| 6. Focused tests cover registration rules and concurrency | Model tests verify derived status, MockMvc tests cover HTTP behavior, and service tests exercise shared course state | `CourseTest.derivesCapacityAvailabilityAndStatus`, `EnrollmentServiceTest.concurrentRequestsRespectSeatCapacityAndRejectDuplicateDrops`, `concurrentDropAndNewEnrollmentPromoteEarliestEligibleWaitlistedStudent` |
| 7. AI assistance and verification are recorded | The [AI assistance record](AI-ASSISTANCE.md) captures prompts, responses, decisions, and verification | Java 21 clean build passed all 20 tests for the assessment-alignment change. Run `./gradlew clean build` to reproduce. |

## Assumptions and limitations

- Registration data resets on restart, and course UUIDs are generated again when the default courses load. Separate service instances do not coordinate.
- The service retains one current state per student and course. It supports retrying after a drop or rejection and has no attempt history or waitlist withdrawal endpoint.
- Completed course codes are seeded. The API has no operation to edit them, so tests use the repository to exercise a change in eligibility between waitlisting and promotion.
- The waitlist grows in memory. Position lookup walks the queue, and course code uniqueness checks scan the catalog under the repository lock. These costs are acceptable for the small assessment dataset.
