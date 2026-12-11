# Course Waitlist Service (Spring Boot + H2)

A bounded Spring Boot course-registration slice implementing enrollment, dropping, and FIFO waitlist promotion for a single course offering, with split `LearnerDataService` and `LearnerEnrollmentService` layers backed by an embedded H2 database, plus an interactive web UI to test the services and execute all acceptance test cases.

## Prerequisites

- **Java:** JDK 21+ (tested with OpenJDK 26.0.1 targeting Java 21)
- **Build Tool:** Apache Maven 3.9+

## Project Structure

- `src/main/java/com/assessment/waitlist/service/data/LearnerDataService.java` — Learner, offering, enrollment, and waitlist persistence (H2 / JPA).
- `src/main/java/com/assessment/waitlist/service/enrollment/LearnerEnrollmentService.java` — Enrollment, drop, capacity enforcement, pessimistic locking, and FIFO waitlist promotion.
- `src/main/java/com/assessment/waitlist/controller/` — REST endpoints for `/api/learners/**` and `/api/offering/**`.
- `src/main/resources/static/` — Interactive test console UI (`index.html`, `styles.css`, `app.js`) with built-in 8-case automated test runner.
- `DESIGN.md` — Architecture, invariants, prerequisite/waitlist policy, concurrency model, and limitations.
- `AI_USE_RECORD.md` — Record of AI prompts, decisions, and verification.

## Setup & Run Instructions

From `/Users/dineshr7m/Code/course-waitlist`:

### Run Automated JUnit Tests

```bash
mvn test
```

### Run the Application & Test Console UI

```bash
mvn spring-boot:run
```

Open **`http://localhost:8080`** in your browser to use the **Course Waitlist Test Console**:
- Manage learners and toggle prerequisite eligibility via **Learner Data Service** (`GET /api/learners`, `PUT /api/learners/{id}`).
- Enroll, drop, reset offering capacity, and inspect live enrolled and FIFO waitlist queues via **Learner Enrollment Service** (`POST /api/offering/enroll`, `POST /api/offering/drop`, `POST /api/offering/reset`, `GET /api/offering/status`).
- Click **Run All Test Cases** to execute all 8 automated acceptance test cases (including a 10-request parallel concurrency test) directly against the live Spring Boot + H2 backend.

The H2 console is also available at `http://localhost:8080/h2-console` (`jdbc:h2:mem:waitlistdb`, username `sa`, empty password).

### Example API Calls

```bash
# 1. Register learners via Learner Data Service
curl -X PUT http://localhost:8080/api/learners/L1 \
  -H "Content-Type: application/json" \
  -d '{"name":"Alice","prerequisiteCompleted":true}'

# 2. Enroll learner via Learner Enrollment Service
curl -X POST http://localhost:8080/api/offering/enroll \
  -H "Content-Type: application/json" \
  -d '{"learnerId":"L1"}'

# 3. Drop learner (promotes earliest eligible waitlisted learner if full)
curl -X POST http://localhost:8080/api/offering/drop \
  -H "Content-Type: application/json" \
  -d '{"learnerId":"L1"}'

# 4. Inspect offering capacity, enrolled list, and FIFO waitlist
curl http://localhost:8080/api/offering/status
```

## Limitations & Follow-Up Risks

- **Local Maven Verification Pending:** Maven was unavailable in the sandboxed environment with network access disabled, so `mvn test` and `mvn spring-boot:run` must be executed locally to download dependencies and run the suite.
- **In-Memory Database:** Uses H2 in-memory storage (`create-drop`), so state does not persist across restarts.
- **Single-Offering Scope:** Configured for one course offering (`CS-301-FALL-2026`) per the assessment scope boundaries.
