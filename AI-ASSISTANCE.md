# How we used AI to build the course registration service

This record follows the work in conversation order. Quoted prompts preserve the user's wording. Where only part of a prompt is shown, it is labeled as an excerpt. The verification entries describe checks the assistant actually ran or results recorded in GitHub Actions. User acceptance is tracked separately.

## 1. Set up the service

**Original prompt excerpts**

> Create a new REST-based microservice named `course-registration-service` using Java 21, Spring Boot 3 and Gradle.

> Follow a standard layered architecture where the controller receives the API request, the validator performs request validation, the service handles business logic and the repository manages in-memory data.

> Verify that the application builds, starts successfully and the initial tests pass. Do not implement any business logic or functional APIs at this stage.

**What we implemented.** The assistant scaffolded the Spring Boot application, packages, configuration, README, Git ignore rules, and startup test. Gradle was a user requirement from the first prompt. The assistant used the Gradle 8.13 wrapper and a Java 21 toolchain to give local builds and CI a consistent entry point. The conversation and Git history contain no Maven implementation or comparison that led to a switch. The user later supplied the GitHub URL after the assistant could not find the repository through the connected account.

**Evidence.** Commit `df8adb8` introduced [build.gradle](build.gradle), the [wrapper configuration](gradle/wrapper/gradle-wrapper.properties), and [CourseRegistrationServiceApplicationTest](src/test/java/com/example/courseregistration/CourseRegistrationServiceApplicationTest.java). The build passed the startup test, and the assistant ran the packaged JAR and observed Tomcat start on a temporary port.

## 2. Add course management

**Original prompt excerpts**

> Create a Course model with course ID, course code, course name, total strength and eligibility criteria represented by prerequisite course codes.
>
> Implement two REST APIs:
>
> - POST /createCourse to create a course with a system-generated unique ID.
> - GET /getCourses to retrieve all courses with their current status. Support an optional courseId parameter to retrieve a specific course.

> Maintain course data in an in-memory repository keyed by course ID. Ensure course codes are unique and duplicate creation requests do not overwrite existing data.

> Restrict the maximum waitlist capacity to 50% of the total course strength, rounded down. Define three course statuses: OPEN when enrollment seats are available, WAITLISTING when enrollment capacity is reached but waitlist space is available, and FULL when both capacities are exhausted. Derive the status and available seats dynamically rather than storing them independently.

> Create a courses.yml file with a few default courses and initialize the in-memory repository during application startup.

**What we implemented.** The user requested both the course APIs and YAML defaults. The defaults let the service start with usable data, and the API lets callers add and inspect courses while it runs. The assistant chose UUIDs, normalized course codes by trimming and uppercasing them, and put the uniqueness check and insertion under the same repository lock. Both startup and HTTP course creation use `CourseService.createCourse`. The initial model derived availability and the three statuses from counts, using the 50% cap requested at this stage.

**Evidence.** The initial stage passed 12 tests. [CourseControllerTest](src/test/java/com/example/courseregistration/controller/CourseControllerTest.java) covers the seed data, creation, duplicate protection, validation, and ID lookup. [CourseTest](src/test/java/com/example/courseregistration/model/CourseTest.java) covered the capacity and status rules of that stage. The assistant developed course management before enrollment, but Git first records both features together in `c3f15b7`. The current [CourseService](src/main/java/com/example/courseregistration/service/CourseService.java) and [courses.yml](src/main/resources/courses.yml) include later changes.

## 3. Add enrollment, dropping, and promotion

**Original prompt excerpts**

> Create Student and Enrollment models and maintain student data in an in-memory repository. Create a students.yml file with default students having different completed courses to test eligibility scenarios.

> Implement the following REST APIs:
>
> - POST /enrollStudent — Enroll, waitlist or reject a student for a given course.
> - DELETE /enrollStudent — Drop an enrolled student and promote the earliest eligible waitlisted student.
> - GET /studentStatus — Retrieve student details, eligibility, enrollment status, rejection reason and waitlist position wherever applicable.

> Maintain ENROLLED, WAITLISTED, REJECTED and DROPPED statuses using appropriate in-memory collections. Use LinkedHashMap for FIFO waitlist management.

> - On dropping an enrolled student, revalidate and promote the earliest eligible waitlisted student. Move ineligible candidates to the rejected collection and continue checking the waitlist.
> - Allow rejected and dropped students to retry enrollment without retaining conflicting status records.

> Ensure enrollment, dropping and promotion are atomic and thread-safe at the course level. Integrate the enrollment state with the existing course APIs so that course status and capacity information always reflect the actual registration state.

**User requirements and AI implementation choices.**

| Decision | What happened and why |
| --- | --- |
| Three domain models | The user requested `Course`, `Student`, and `Enrollment` across the two feature prompts. The assistant kept one enrollment record type with an `EnrollmentStatus` enum. Moving a student changes the current state of that record. `CourseEnrollments` owns the collections and is a repository class. The available record does not show a proposal to create an entity for each status. |
| In-memory collections and FIFO | In-memory storage and `LinkedHashMap` for the queue were user requirements. The assistant used `HashMap` for enrolled and inactive states, where ordering has no role, and `ConcurrentHashMap` for student records shared across courses. The waitlist uses student IDs as keys and insertion order for promotion. State replacement removes the previous entry before writing the next one. |
| Course-level synchronization | The user required atomicity for one course. The assistant used Java's `synchronized` monitor on that course's `CourseEnrollments` object. One monitor covers the drop, eligibility recheck, promotion, and capacity snapshots. This fits the single-process design with no cross-course transactions or need for timed or interruptible lock acquisition. The implementation uses no `ReentrantLock`. The available conversation and committed source do not show a `ReentrantLock` prototype or formal rejection. |
| Duplicate active enrollment | The user required that duplicate requests create no duplicate records. The assistant selected HTTP `409 Conflict` for a student already enrolled or waitlisted. The check runs before mutation, so a repeated request preserves the existing enrollment or queue position. Students in `REJECTED` or `DROPPED` can retry. |
| Ineligible candidates at promotion | Moving an ineligible candidate to the rejected collection was a user instruction. The assistant implemented it by removing that queue entry, storing `REJECTED` with the missing prerequisites, and checking the next candidate under the same lock. |

**Evidence.** The enrollment-stage build passed 18 tests before the combined commit `c3f15b7`. The central code is [EnrollmentService](src/main/java/com/example/courseregistration/service/EnrollmentService.java), [CourseEnrollments](src/main/java/com/example/courseregistration/repository/CourseEnrollments.java), and [EligibilityValidator](src/main/java/com/example/courseregistration/validator/EligibilityValidator.java). [EnrollmentServiceTest](src/test/java/com/example/courseregistration/service/EnrollmentServiceTest.java) includes `skipsIneligibleHeadAndPromotesNextEligibleStudent`, `preservesFifoOrderWhenDuplicateIsRejected`, and `simultaneousEnrollmentOfSameStudentCreatesOneEntry`. The suite also exercised competing drops and seat capacity. [EnrollmentControllerTest](src/test/java/com/example/courseregistration/controller/EnrollmentControllerTest.java) exercised the HTTP responses and checked that missing prerequisites produced a rejection.

## 4. Make the service easier to run and inspect

**Original prompt excerpts**

> ok So I am not testing it yet. Please go ahead to move all the changes to git. update the readme files on the things needed to run it  and steps to run it on any machine who get the project to run. can you add swagger capabilities as well so that while running the project it will open the swagger page by defaultand people can see the api details and test it.

> I think downloading gradle and adding in home path is also very important before running gradle command in shell. so can you add that also as a prerequisite with the required version as well.

> Can you update the project with github action which can build test and create an ghcr image and post it there so it can be used to deploy on docker?

**What changed.** The assistant added springdoc and made Swagger UI the HTTP root. It documented the two response shapes of `GET /getCourses` without changing the endpoint. The README then clarified that Gradle 8.13 and a PATH entry are useful for direct `gradle` commands, while the wrapper downloads that version itself. For Docker, the assistant built a workflow that tests first and publishes the tested JAR in an AMD64 and ARM64 image from `main`.

**Evidence.** Commit `c3f15b7` includes Swagger and the run instructions. The assistant started the packaged JAR and checked that the root loads Swagger and that OpenAPI exposes all five operations. Commit `677139a` covers Gradle prerequisites. Commit `5c39ffc` adds the [Dockerfile](Dockerfile) and [GitHub Actions workflow](.github/workflows/build-and-publish.yml). The assistant ran the local image and verified Swagger over HTTP, then checked both architecture manifests in GHCR after the [first publish run](https://github.com/parnik1989/course-registration/actions/runs/47388257257).

## 5. Review the acceptance criteria

**Original prompt excerpts**

> now the project is running and it is ready condition. lets go with acceptance criteria: Enrollment succeeds when capacity remains and the learner satisfies the stated prerequisite rule.

> 5. Invalid requests and duplicate drops return clear results without corrupting enrollment, capacity, or waitlist
> state.
> 6. Tests cover available capacity, full capacity, duplicate requests, FIFO promotion, prerequisite failure, and
> invalid or repeated drops. If the starter uses concurrent requests, preserve its transaction or locking pattern
> and add a focused concurrency test where practical.
> 7. Use AI for at least one engineering activity. Record the prompts used, relevant AI response or summary,
> whether each suggestion was accepted, edited, or rejected, and how the resulting work was verified.

**What changed.** The assistant checked the criteria against the code and identified an opportunity to verify malformed and repeated drops together through the HTTP API. Commit `3e3e6bf` added that regression test, documented the eligibility and promotion policy, and created the first version of this record. The existing registration logic and locking were retained.

**Evidence.** The Java 21 clean build passed 19 tests. `EnrollmentControllerTest.invalidAndRepeatedDropsPreserveCapacityAndWaitlist` checks a malformed course ID, an unknown student, and a repeat drop. It checks seats and queue counts to show the unsuccessful requests leave state intact.

## 6. Correct the waitlist policy after reading the assessment

**Original prompt excerpts**

> Review the current implementation against the original course registration assessment.
>
> Remove the 50% waitlist capacity restriction because the assignment requires eligible students to join the waitlist when enrollment capacity is reached. Update the course status calculation, API responses and related tests accordingly.
>
> Add a small default demonstration course with two seats and sufficient eligible and ineligible students in the YAML files to demonstrate enrollment, FIFO waitlisting, rejection and promotion without creating additional data manually.
>
> Add a focused concurrency test for simultaneous drop and enrollment requests when students are already waitlisted. Verify that the earliest eligible waitlisted student receives the available seat.

**What changed.** The original assessment says eligible learners join the queue when the course is full and does not set a queue cap. The user explicitly requested replacing the earlier 50% rule. The assistant removed capacity-based rejection for eligible students, removed `FULL` and the finite-waitlist fields from the course response, and added `waitlistedCount`. A course with no available seats now reports `WAITLISTING`. The API routes, per-course monitor, and policy of rejecting an ineligible candidate at promotion were retained.

The assistant added `DEMO201`, a two-seat course that requires `CS101`. The seed files now provide four eligible students and two ineligible students, letting a reviewer fill the course, queue two students in order, reject a student for missing a prerequisite, and observe a promotion. The new concurrency test starts a drop and a fresh enrollment against an existing queue. It checks that the first candidate, now ineligible, is rejected, that the earliest eligible student gets the seat, and that the newcomer remains behind the next waiting student.

**Evidence.** Commit `0432c78` records the changes. `EnrollmentControllerTest.enrollsWaitlistsRejectsAndPromotesThroughHttp` now uses the seeded demo, including a queue longer than the old limit. `EnrollmentServiceTest.concurrentDropAndNewEnrollmentPromoteEarliestEligibleWaitlistedStudent` covers the race. The Java 21 command `./gradlew --offline --no-daemon clean build` passed all 20 tests. The [publish run](https://github.com/parnik1989/course-registration/actions/runs/47392323233) succeeded, and the assistant verified that GHCR's `latest` digest matched the commit tag. A later local Docker check verified that Swagger loaded and `GET /getCourses` returned `DEMO201`.

## Pending confirmation and manual verification

- **User acceptance walkthrough.** The conversation confirms that the user started the Docker container and reported trouble reaching Swagger. The assistant diagnosed the missing port mapping and verified Swagger and the seeded course from the host. There is no recorded user-run walkthrough covering enrollment, FIFO promotion, and rejection. The [README walkthrough](README.md#clone-build-and-run) is available for that check.
- **Earlier alternatives.** If there was a separate conversation comparing build tools, trying a different locking approach, or rejecting status-specific entities, its original wording and results are pending confirmation. This record attributes only the choices and dispositions visible in the available conversation and committed code.
