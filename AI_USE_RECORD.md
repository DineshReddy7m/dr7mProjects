# AI Prompt & Use Record

## Activity 1: Architecture Decomposition & Service Split

- **Prompt Summary:** Design a Spring Boot Java 21 project for a single-offering course waitlist with `LearnerDataService` and `LearnerEnrollmentService` split cleanly, backed by an embedded H2 database.
- **AI Output Summary:** Proposed a layered Spring Boot 3.4.5 architecture with JPA entities (`Learner`, `CourseOffering`, `Enrollment`, `WaitlistEntry`), Spring Data JPA repositories, `LearnerDataService` owning all persistence, and `LearnerEnrollmentService` owning enrollment, drop, and FIFO waitlist-promotion logic.
- **Disposition:** **Accepted with edits.** Enforced a strict boundary where `LearnerEnrollmentService` depends only on `LearnerDataService` (not directly on repositories), and added separate REST controllers (`LearnerDataController` and `EnrollmentController`).
- **Informed Files:** `pom.xml`, `CourseWaitlistApplication.java`, `LearnerDataService.java`, `LearnerEnrollmentService.java`, `LearnerDataController.java`, `EnrollmentController.java`.

## Activity 2: Waitlist Policy & Concurrency Design

- **Prompt Summary:** Define consistent handling for ineligible learners at the front of the waitlist and prevent race conditions under concurrent enrollment/drop requests.
- **AI Output Summary:** Suggested using `LockModeType.PESSIMISTIC_WRITE` on `CourseOffering` inside `@Transactional` methods and applying a "Skip and Retain" policy when scanning `WaitlistEntry` ordered by `id ASC`.
- **Disposition:** **Accepted.** Verified that locking the single `CourseOffering` row avoids deadlocks and guarantees `enrolledCount <= capacity`, while `id ASC` provides deterministic FIFO ordering without clock-skew issues.
- **Informed Files:** `CourseOfferingRepository.java`, `LearnerEnrollmentService.java`, `DESIGN.md`.

## Activity 3: Test Suite Generation

- **Prompt Summary:** Create JUnit 5 and MockMvc tests covering available capacity, full capacity waitlisting, duplicate requests, FIFO promotion, prerequisite failure, skip-and-retain policy, invalid/repeated drops, and concurrent enrollments.
- **AI Output Summary:** Generated `LearnerEnrollmentServiceTest` (including a 10-thread `ExecutorService` + `CountDownLatch` concurrency test) and `EnrollmentControllerIntegrationTest`.
- **Disposition:** **Accepted with edits.** Added explicit verification for regaining eligibility after being skipped on the waitlist and asserted zero duplicate IDs in both enrolled and waitlisted lists.
- **Informed Files:** `LearnerEnrollmentServiceTest.java`, `EnrollmentControllerIntegrationTest.java`.

## Verification Evidence

- Reviewed all entity constraints (`uk_enrollment_offering_learner`, `uk_waitlist_offering_learner`), transaction boundaries (`@Transactional`), and HTTP status mappings (`400`, `422`, `200`).
- **Note:** Automated test execution (`mvn test`) could not be run inside the restricted sandbox because Maven is not preinstalled and network access is disabled; run `mvn test` locally to verify all tests pass.
