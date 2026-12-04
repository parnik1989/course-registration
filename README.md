# Course Registration Service

A Java 21 and Spring Boot 3 scaffold for a REST service. This initial setup contains the application entry point and a startup smoke test.

## Build and run

Install JDK 21 and set `JAVA_HOME` to its installation directory. Use `gradlew.bat` in place of `./gradlew` on Windows.

```sh
./gradlew build
./gradlew bootRun
```

The embedded HTTP server uses port 8080 by default. Run the test on its own with `./gradlew test`.

## Package structure

The base package is `com.example.courseregistration`. Requests will flow from the controller through validation to the service, which will use the repository for in-memory data.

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
