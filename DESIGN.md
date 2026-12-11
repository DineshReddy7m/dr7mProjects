# Design Specification: Course Waitlist Service

## 1. Scope & Service Boundary

This project implements a bounded course-registration slice for **one course offering** (`CS-301-FALL-2026` by default, configurable via `application.properties`), backed by an embedded **H2 in-memory database** (`jdbc:h2:mem:waitlistdb`).

The application is split into two distinct services with a strict dependency boundary:

1. **`LearnerDataService`** (`com.assessment.waitlist.service.data.LearnerDataService`)
   - **Responsibility:** Owns all persistence, retrieval, and prerequisite-eligibility data for `Learner`, `CourseOffering`, `Enrollment`, and `WaitlistEntry` entities via Spring Data JPA repositories.
   - **API Boundary:** Exposes `PUT /api/learners/{learnerId}` and `GET /api/learners/{learnerId}` via `LearnerDataController`.

2. **`LearnerEnrollmentService`** (`com.assessment.waitlist.service.enrollment.LearnerEnrollmentService`)
   - **Responsibility:** Owns enrollment, dropping, capacity enforcement, and FIFO waitlist-promotion business logic inside `@Transactional` boundaries.
   - **Dependency Rule:** Interacts exclusively with `LearnerDataService` (never directly with JPA repositories).
   - **API Boundary:** Exposes `POST /api/offering/enroll`, `POST /api/offering/drop`, and `GET /api/offering/status` via `EnrollmentController`.

## 2. Data Model (H2 / JPA)

| Table | Key Columns | Constraints / Notes |
| --- | --- | --- |
| `learners` | `learner_id` (PK), `name`, `prerequisite_completed` | Tracks prerequisite eligibility per learner. |
| `course_offerings` | `offering_id` (PK), `course_code`, `title`, `capacity` | Single offering row; locked with `PESSIMISTIC_WRITE` during mutations. |
| `enrollments` | `id` (PK, identity), `offering_id`, `learner_id`, `enrolled_at` | Unique constraint on `(offering_id, learner_id)`. |
| `waitlist_entries` | `id` (PK, identity), `offering_id`, `learner_id`, `created_at` | Unique constraint on `(offering_id, learner_id)`; `id ASC` defines strict FIFO order. |

## 3. REST API Design

- `PUT /api/learners/{learnerId}` — Upserts learner name and `prerequisiteCompleted` flag (`200 OK`).
- `GET /api/learners/{learnerId}` — Returns learner record (`200 OK` or `404 Not Found`).
- `POST /api/offering/enroll` — Body: `{"learnerId": "..."}`.
  - `200 OK`: `ENROLLED`, `WAITLISTED`, `ALREADY_ENROLLED`, `ALREADY_WAITLISTED`.
  - `422 Unprocessable Entity`: `PREREQUISITE_NOT_MET`.
  - `400 Bad Request`: `INVALID_REQUEST` (blank or unknown `learnerId`).
- `POST /api/offering/drop` — Body: `{"learnerId": "..."}`.
  - `200 OK`: `DROPPED`, `DROPPED_AND_PROMOTED` (includes `promotedLearnerId`), `REMOVED_FROM_WAITLIST`, `NOT_ENROLLED`.
  - `400 Bad Request`: `INVALID_REQUEST`.
- `GET /api/offering/status` — Returns capacity, enrolled count/IDs, and FIFO waitlisted IDs (`200 OK`).

## 4. Enrollment & Capacity Invariants

1. **Capacity Bound:** `count(enrollments for offering) <= course_offerings.capacity` at all times.
2. **Uniqueness:** A learner appears at most once in `enrollments` and at most once in `waitlist_entries` for the offering, and never in both simultaneously.
3. **Eligibility Gate:** Only learners with `prerequisiteCompleted == true` can be enrolled or promoted.
4. **Idempotent / Non-Corrupting Errors:** Duplicate enrollments (`ALREADY_ENROLLED`, `ALREADY_WAITLISTED`), duplicate or non-enrolled drops (`NOT_ENROLLED`), and invalid learner IDs (`INVALID_REQUEST`) leave capacity, enrollments, and waitlist state unchanged.

## 5. Prerequisite & Waitlist Promotion Policy

- **Prerequisite Rule:** A learner must exist in `LearnerDataService` and have `prerequisiteCompleted == true` at the moment of enrollment or promotion. Ineligible learners are rejected on `enroll` (`PREREQUISITE_NOT_MET`) and do not enter the waitlist.
- **Ineligible Waitlisted Learner Policy (Skip and Retain):** If a waitlisted learner's `prerequisiteCompleted` flag becomes `false` before a seat opens, they are **skipped** during promotion (neither enrolled nor promoted) and **retained** at their original FIFO waitlist position. Promotion continues scanning in `id ASC` order to promote the earliest eligible learner behind them. If the skipped learner later regains eligibility and another seat opens, they are promoted in FIFO order.
- **Tradeoff:** Retaining ineligible waitlisted learners preserves their queue fairness if eligibility is temporarily revoked, at the cost of keeping stale ineligible entries in the waitlist until they drop or regain eligibility.

## 6. Concurrency & Persistence Approach

- Both `enroll` and `drop` execute inside Spring `@Transactional` methods and acquire a database-level **`LockModeType.PESSIMISTIC_WRITE`** lock on the `CourseOffering` row (`SELECT c FROM CourseOffering c WHERE c.offeringId = :offeringId`) via `CourseOfferingRepository.findByIdForUpdate`.
- Serializing mutations on the single offering row prevents race conditions (e.g., two concurrent requests both observing `enrolledCount < capacity` and over-enrolling, or a drop missing a concurrent waitlist insertion).
- **Tradeoff:** Pessimistic locking on the offering row is simple, deadlock-free (single locked row per transaction), and appropriate for a single-offering service, though it serializes throughput per offering.

## 7. Limitations & Follow-Up Risks

- **Build/Test Execution Environment:** Code and tests were authored in this workspace, but Maven is not installed in the sandboxed environment and network access is disabled, so `mvn test` must be run locally to download Spring Boot/H2 dependencies and verify compilation and test execution.
- **In-Memory H2 Lifecycle:** Data is stored in H2 memory (`jdbc:h2:mem:waitlistdb`) and resets on application restart; switching to file-backed H2 or PostgreSQL/MySQL requires only datasource configuration changes.
- **Single-Instance Locking:** Pessimistic row locking works across threads within a single JVM/database instance; horizontal scaling across multiple app instances would require an external shared database rather than in-memory H2.
- **Same-Millisecond / Thread Scheduling Order:** In concurrent bursts, FIFO order reflects the order in which transactions acquire the database lock, not client wall-clock request time.
