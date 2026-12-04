# Course Registration Service

A Java 21 and Spring Boot 3 REST service for managing courses and student enrollment.

## Prerequisites

- A JDK 21 distribution for your operating system. Set `JAVA_HOME` to the JDK installation directory, add its `bin` directory to `PATH`, and confirm that `java -version` reports Java 21.
- Git to clone the repository, or a downloaded copy of the project.
- Gradle 8.13 if you want to run `gradle` directly. Download and extract the distribution, add the extracted `gradle-8.13/bin` directory to `PATH`, then open a new terminal and confirm that `gradle --version` reports 8.13. On macOS or Linux, update `PATH` in your shell profile. On Windows, add the `bin` directory to your user `Path` environment variable. The included wrapper (`./gradlew` or `gradlew.bat`) downloads Gradle 8.13 automatically and requires no separate Gradle installation or PATH entry.
- Internet access on the first build so the Gradle Wrapper can download Gradle and dependencies. The project uses in-memory storage and needs no database or credentials.

## Clone, build, and run

```sh
git clone https://github.com/parnik1989/course-registration.git
cd course-registration
```

On macOS or Linux:

```sh
./gradlew clean build
./gradlew bootRun
```

On Windows PowerShell:

```powershell
.\gradlew.bat clean build
.\gradlew.bat bootRun
```

Keep the terminal running and visit [http://localhost:8080/](http://localhost:8080/). The application root opens Swagger UI. Pick an endpoint and select **Try it out** to send a request. The raw OpenAPI document is available at [/v3/api-docs](http://localhost:8080/v3/api-docs).

To try the full flow in Swagger UI, run `GET /getCourses` and copy the UUID for `DEMO201`, which has two seats and requires `CS101`.

1. Submit `POST /enrollStudent` in order for `S001`, `S002`, `S005`, and `S006`. The first two enroll and the next two receive waitlist positions 1 and 2.
2. Submit the same request for `S003` or `S004`. Both are missing `CS101` and receive `REJECTED`.
3. Drop `S001` with `DELETE /enrollStudent`. Use `GET /studentStatus` to check that `S005` is enrolled and `S006` is now first on the waitlist.

Press Ctrl+C to stop the server. To use another port, run `./gradlew bootRun --args=--server.port=8081` on macOS or Linux, or `.\gradlew.bat bootRun --args=--server.port=8081` in PowerShell, then open port 8081 in the browser.

The build includes the automated tests. To run only the tests, use `./gradlew test` or `.\gradlew.bat test`. After a successful build, you can also launch the packaged application with `java -jar build/libs/course-registration-service.jar`.

## Run with Docker

GitHub Actions builds and tests pull requests to `main`. Successful builds pushed to `main` publish Linux images for AMD64 and ARM64 to GitHub Container Registry, tagged `latest` and `sha-<full-commit-sha>`. You can also run the workflow manually from GitHub Actions on `main`.

On a machine with Docker, pull and run the published image:

```sh
docker pull ghcr.io/parnik1989/course-registration:latest
docker run --rm -p 8080:8080 ghcr.io/parnik1989/course-registration:latest
```

Open [Swagger UI](http://localhost:8080/). If the package is private, run `docker login ghcr.io` first with your GitHub username and a classic personal access token that has `read:packages` scope and access to the package. Use the commit-specific tag instead of `latest` to deploy a particular build. Course and enrollment changes reset when the container restarts.

To build the image locally, run `./gradlew build` (or `.\gradlew.bat build` on Windows), then run `docker build -t course-registration-service .`.

## Package structure

The base package is `com.example.courseregistration`. The controller delegates to the course service, which validates requests before writing to the in-memory repository.

| Package | Responsibility |
| --- | --- |
| `controller` | Receive REST requests and return responses |
| `validator` | Validate incoming requests |
| `service` | Apply business rules |
| `repository` | Manage in-memory data |
| `model` | Represent domain data |
| `dto` | Define request and response payloads |
| `config` | Configure application components |
| `exception` | Handle application exceptions and map them to HTTP responses |

## Course API

| Request | Success response |
| --- | --- |
| `POST /createCourse` | `201 Created` with the course and a `Location` header |
| `GET /getCourses` | `200 OK` with an array of courses |
| `GET /getCourses?courseId=<uuid>` | `200 OK` with one course |

Example JSON body for `POST /createCourse`:

```json
{
  "courseCode": "CS301",
  "courseName": "Algorithms",
  "totalStrength": 25,
  "prerequisiteCourseCodes": ["CS201"]
}
```

The course code, name, and positive total strength are required. The prerequisite list defaults to empty. Course codes are trimmed and uppercased before the uniqueness check. Invalid requests return `400`, unknown course IDs return `404`, and duplicate codes return `409`.

Responses include `availableSeats`, `waitlistedCount`, and current status. A course is `OPEN` while enrollment seats are available and `WAITLISTING` once all seats are taken. Eligible students can join an uncapped FIFO waitlist when all seats are taken.

The service loads defaults from `src/main/resources/courses.yml` on startup. All courses start with zero enrolled and waitlisted students. Data is held in memory, and startup generates new IDs for the defaults.

## Student enrollment API

| Request | Result |
| --- | --- |
| `POST /enrollStudent` | Submit a JSON body with `studentId` and `courseId`. Returns `200 OK` with the enrollment decision, including recorded rejections. |
| `DELETE /enrollStudent?studentId=<id>&courseId=<uuid>` | Returns `200 OK` with the student's `DROPPED` status. The first eligible student on the waitlist is promoted in the same operation. |
| `GET /studentStatus?studentId=<id>&courseId=<uuid>` | Returns `200 OK` with student details, current eligibility, missing prerequisites, enrollment status, and any rejection reason or waitlist position. |

A student is eligible when their completed courses include every prerequisite course code. When a seat opens, the service rechecks waitlisted students in arrival order. A candidate who no longer meets the prerequisites is removed from the waitlist and marked `REJECTED` with the missing codes. The service checks the next candidate and leaves the seat open if nobody qualifies. A rejected or dropped student can make a new enrollment request.

Waitlist positions start at 1. A known student with no enrollment attempt for the course has a null enrollment status. Unknown students or courses return `404`, invalid inputs return `400`, and duplicate active registrations or attempts to drop a course without an enrolled status return `409`.

The service loads default students from `src/main/resources/students.yml`. For example, `S001` has completed `CS101` and is eligible for `CS201`, while `S003` is missing that prerequisite. Student enrollment state is held in memory.

## Enrollment design and limitations

Each course holds its enrollment and FIFO waitlist in memory. One lock per course makes enrollment, a drop with promotion, and course capacity reads atomic for that course. The number of enrolled students cannot exceed the course strength, and a student has at most one current status per course. Course responses derive available seats and waitlist size from that same state.

The lock coordinates requests within one service instance. A restart clears registrations, and separate instances do not share state. Eligibility uses completed course codes from the student records. The API has no operation to edit those codes, so the promotion-time revalidation scenario is demonstrated by an automated test.
