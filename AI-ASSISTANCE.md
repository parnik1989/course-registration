# AI assistance record

## Prompts used

- **Enrollment implementation** — The user asked to extend course management with student enrollment, prerequisite validation, FIFO waitlisting, eligible promotion on drop, retryable rejected and dropped statuses, and course-level atomicity. The prompt also asked for unit and controller tests covering concurrency and duplicate requests.
- **Acceptance review** — The user asked to check that eligible learners enroll when seats are available, eligible learners waitlist once when capacity is reached, drops promote the earliest eligible candidate, ineligible learners follow a documented policy, and invalid or repeated drops preserve state. The prompt requested targeted tests and a record of AI-assisted work.

## AI output and decisions

| Prompt | AI response summary | Disposition | Verification |
| --- | --- | --- | --- |
| Enrollment implementation | Use a `LinkedHashMap` for FIFO and one lock per course for enrollment, dropping, promotion, and course capacity snapshots. | Accepted and implemented. | The service tests execute simultaneous enrollment and drops, check that capacity is respected, and verify that two submissions for the same learner create one enrollment. |
| Enrollment implementation | Recheck prerequisites on promotion, move an ineligible candidate to `REJECTED`, and continue to the next candidate. | Accepted and implemented. | The service tests change the head candidate's completed courses, confirm the candidate is rejected, and confirm the next eligible candidate is promoted. Controller tests cover prerequisite failure on enrollment. |
| Acceptance review | Preserve the existing registration logic and add an HTTP regression test for malformed and repeated drops. Document the prerequisite and promotion policy in the README. | Accepted and implemented. | The regression test checks HTTP `400` and `409`, verifies that a repeat drop does not free a second seat, and checks the resulting course availability. |

## Build evidence

Ran `./gradlew --offline --no-daemon clean build` with Java 21. All 19 tests passed, including the new HTTP drop regression and the existing concurrency tests.
