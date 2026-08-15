# Coding Exam Platform Prework

Generated for the project folder:

`/Users/soumyadeepxd/Developer/clgproj`

## Project Goal

This project is a self-hosted LAN coding exam platform, similar to a small LeetCode/HackerEarth-style exam system.

The planned system has three main parts:

- `server/`: Spring Boot backend running on the admin machine.
- `client/`: JavaFX student exam client.
- `common/`: shared DTOs and enums used by server and client.

The long-term platform requirements include:

- PostgreSQL-backed exam/problem/student data.
- Admin APIs and later a Thymeleaf dashboard.
- QR-code login from college ID cards.
- Student allowlist validation before exam login.
- Docker-based judging for code submissions.
- JavaFX kiosk lockdown and violation reporting later in the build.

The build is being done phase-by-phase. The current implemented work covers Phase 1, Phase 2, and a small partial start on Phase 3.

## Required Tech Stack

The requested stack is:

- Java 21
- Spring Boot 3.x
- Spring Web
- Spring Security
- Spring WebSocket/STOMP
- Spring Data JPA
- Bean Validation
- PostgreSQL 16 via Docker Compose
- Flyway migrations
- Maven multi-module build
- JavaFX 21 client
- ZXing and Webcam Capture for QR scanning later
- JNA for lockdown hooks later
- Docker CLI execution for judge sandboxing

The project currently uses Maven Wrapper, so it can be built with `./mvnw` without installing Maven globally.

## QR Code Context

Confirmed college QR payload format:

```text
12024002028219|CSE(AIML)|B.Tech|304202400900914
```

Field order:

1. `enrollment_no`
2. `department`
3. `course`
4. `registration_no`

Security decision for Phase 1:

- QR scan alone is not trusted as authentication.
- The server will validate `enrollment_no + registration_no` against a pre-imported student allowlist.
- Login attempts will later be logged in `login_audit`.
- Stronger auth, such as photo capture or signed QR cards, is intentionally deferred.

## Phase 1 Implemented

Phase 1 requested:

1. Maven multi-module skeleton.
2. `server`, `client`, and `common` modules.
3. Docker Compose for PostgreSQL.
4. Flyway migrations for all required tables.

Implemented files:

- `pom.xml`: parent Maven project.
- `common/pom.xml`: shared module.
- `server/pom.xml`: Spring Boot backend module.
- `client/pom.xml`: JavaFX client module.
- `compose.yaml`: PostgreSQL 16 Docker Compose service.
- `.env.example`: sample local environment variables.
- `.mvn/wrapper/maven-wrapper.properties`, `mvnw`, `mvnw.cmd`: Maven Wrapper.
- `server/src/main/resources/application.yml`: environment-driven server/database config.
- `server/src/main/resources/db/migration/V1__initial_schema.sql`: Flyway schema.
- `server/src/main/java/com/clgexam/server/CodingExamServerApplication.java`: Spring Boot entry point.
- `server/src/main/java/com/clgexam/server/web/StatusController.java`: basic `/api/status` endpoint.
- `server/src/main/java/com/clgexam/server/config/SecurityConfig.java`: temporary no-auth security config.
- `client/src/main/java/com/clgexam/client/CodingExamClientApplication.java`: JavaFX skeleton window.

Database tables implemented by Flyway:

- `students`
- `exams`
- `exam_enrollment`
- `problems`
- `test_cases`
- `exam_sessions`
- `submissions`
- `violations`
- `login_audit`

## Phase 2 Implemented

Phase 2 requested admin CRUD APIs with no auth yet.

Implemented endpoints:

```text
POST /api/admin/students/import
POST /api/admin/exams
POST /api/admin/exams/{examId}/enroll
POST /api/admin/exams/{examId}/problems
POST /api/admin/problems/{problemId}/test-cases
```

Admin behavior implemented:

- Student CSV import accepts:
  - `enrollment_no`
  - `registration_no`
  - `department`
  - `course`
  - `name`
- Duplicate students are skipped using `(enrollment_no, registration_no)`.
- Exam creation validates `start_time < end_time` and `duration_minutes > 0`.
- Exam enrollment supports:
  - JSON list of student IDs.
  - CSV upload with `enrollment_no,registration_no`.
- Problem creation supports title, statement, constraints, starter code, and time/memory limits.
- Test case creation supports input, expected output, and sample flag.
- Responses use appropriate HTTP status codes:
  - `201` for creates/imports.
  - `400` for validation or malformed CSV input.
  - `404` for missing exams/problems.
  - `409` for duplicate exam enrollment conflicts.

Server-side files added for Phase 2:

- `server/src/main/java/com/clgexam/server/domain/StudentEntity.java`
- `server/src/main/java/com/clgexam/server/domain/ExamEntity.java`
- `server/src/main/java/com/clgexam/server/domain/ExamEnrollmentEntity.java`
- `server/src/main/java/com/clgexam/server/domain/ProblemEntity.java`
- `server/src/main/java/com/clgexam/server/domain/TestCaseEntity.java`
- `server/src/main/java/com/clgexam/server/repository/StudentRepository.java`
- `server/src/main/java/com/clgexam/server/repository/ExamRepository.java`
- `server/src/main/java/com/clgexam/server/repository/ExamEnrollmentRepository.java`
- `server/src/main/java/com/clgexam/server/repository/ProblemRepository.java`
- `server/src/main/java/com/clgexam/server/repository/TestCaseRepository.java`
- `server/src/main/java/com/clgexam/server/service/AdminService.java`
- `server/src/main/java/com/clgexam/server/web/admin/AdminController.java`
- `server/src/main/java/com/clgexam/server/web/error/ApiErrorResponse.java`
- `server/src/main/java/com/clgexam/server/web/error/BadRequestException.java`
- `server/src/main/java/com/clgexam/server/web/error/ConflictException.java`
- `server/src/main/java/com/clgexam/server/web/error/GlobalExceptionHandler.java`
- `server/src/main/java/com/clgexam/server/web/error/NotFoundException.java`

Shared DTOs added for Phase 2:

- `common/src/main/java/com/clgexam/common/dto/admin/AddTestCaseRequest.java`
- `common/src/main/java/com/clgexam/common/dto/admin/BulkEnrollmentResponse.java`
- `common/src/main/java/com/clgexam/common/dto/admin/CreateExamRequest.java`
- `common/src/main/java/com/clgexam/common/dto/admin/CreateProblemRequest.java`
- `common/src/main/java/com/clgexam/common/dto/admin/EnrollStudentsRequest.java`
- `common/src/main/java/com/clgexam/common/dto/admin/ExamResponse.java`
- `common/src/main/java/com/clgexam/common/dto/admin/ProblemResponse.java`
- `common/src/main/java/com/clgexam/common/dto/admin/StudentImportResponse.java`
- `common/src/main/java/com/clgexam/common/dto/admin/TestCaseResponse.java`

## Shared Common Module

DTOs currently present:

- `QrLoginRequest`
- `QrLoginResponse`
- `SubmissionRequest`
- `SubmissionResponse`
- `ViolationRequest`
- Admin request/response DTOs listed above.

Enums currently present:

- `ExamStatus`
- `SessionStatus`
- `Verdict`
- `ViolationType`

`Verdict` currently includes:

- `AC`
- `CE`
- `WA`
- `TLE`
- `MLE`
- `RE`
- `PENDING`

`CE` was added during the partial Phase 3 judge work to represent compile errors distinctly.

## Phase 3 Partial Work Started

The user requested Step 3: Docker-based Java judge engine for `POST /api/submissions`.

Work started but was interrupted before completion.

Partial files/changes already added:

- `common/src/main/java/com/clgexam/common/model/Verdict.java`
  - Added `CE`.
- `common/src/main/java/com/clgexam/common/dto/SubmissionResponse.java`
  - Expanded response shape to include:
    - `submission_id`
    - `verdict`
    - `score`
    - `diagnostic`
    - per-test-case result list
- `server/src/main/java/com/clgexam/server/domain/SubmissionEntity.java`
  - Added JPA mapping for `submissions`.
- `server/src/main/java/com/clgexam/server/repository/SubmissionRepository.java`
  - Added repository.
- `server/src/main/java/com/clgexam/server/repository/TestCaseRepository.java`
  - Added `findByProblem_IdOrderByIdAsc(Long problemId)`.

Not yet implemented for Phase 3:

- `POST /api/submissions` controller.
- Judge service.
- Docker `javac Main.java` compile step.
- Docker per-test-case run step.
- Timeout handling.
- Memory-limit verdict handling.
- Output comparison.
- Saving completed judged submission from endpoint.
- Curl tests for `AC`, `WA`, and `TLE`.

Important: if continuing Phase 3, start from the partial files above instead of recreating them.

## Graphify/Tooling Files Present

Graphify-related tool config files are present in the project folder:

- `AGENTS.md`
- `CLAUDE.md`
- `.codex/skills/graphify/...`
- `.claude/skills/graphify/...`
- `.codex/hooks.json`
- `.claude/settings.json`

These appear to be assistant/tooling configuration files, not application runtime files.

There is also a local `.env` file. Do not publish or paste its contents unless intentionally sharing local configuration.

## Current Build/Run Commands

Build all modules:

```sh
cd /Users/soumyadeepxd/Developer/clgproj
./mvnw clean verify
```

Start PostgreSQL:

```sh
docker compose up -d postgres
```

Run the Spring Boot server:

```sh
./mvnw -pl server spring-boot:run
```

Check the server:

```sh
curl http://localhost:8080/api/status
```

Run the JavaFX skeleton:

```sh
./mvnw -pl client javafx:run
```

## Phase 2 Curl Smoke Test

Start the server first, then in another terminal:

```sh
BASE=http://localhost:8080
TMPDIR=$(mktemp -d)

cat > "$TMPDIR/students.csv" <<'CSV'
enrollment_no,registration_no,department,course,name
12024002028219,304202400900914,CSE(AIML),B.Tech,Asha Sharma
12024002028220,304202400900915,CSE(AIML),B.Tech,Rahul Sen
12024002028219,304202400900914,CSE(AIML),B.Tech,Asha Duplicate
CSV

curl -sS -w "\nHTTP %{http_code}\n" \
  -F "file=@$TMPDIR/students.csv" \
  "$BASE/api/admin/students/import"

curl -sS -o "$TMPDIR/exam.json" -w "create exam HTTP %{http_code}\n" \
  -H "Content-Type: application/json" \
  -d '{"title":"Phase 2 Demo Exam","start_time":"2026-07-15T10:00:00","end_time":"2026-07-15T12:00:00","duration_minutes":120}' \
  "$BASE/api/admin/exams"

cat "$TMPDIR/exam.json"
EXAM_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$TMPDIR/exam.json")

curl -sS -w "\nHTTP %{http_code}\n" \
  -H "Content-Type: application/json" \
  -d '{"student_ids":[1,2]}' \
  "$BASE/api/admin/exams/$EXAM_ID/enroll"

curl -sS -o "$TMPDIR/problem.json" -w "create problem HTTP %{http_code}\n" \
  -H "Content-Type: application/json" \
  -d '{"title":"Two Sum","statement":"Read two integers and print their sum.","constraints":"-10^9 <= a,b <= 10^9","starter_code_java":"import java.util.*; class Main { public static void main(String[] args) {} }","starter_code_python":"a,b=map(int,input().split())","time_limit_ms":2000,"memory_limit_mb":256}' \
  "$BASE/api/admin/exams/$EXAM_ID/problems"

cat "$TMPDIR/problem.json"
PROBLEM_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$TMPDIR/problem.json")

curl -sS -w "\nHTTP %{http_code}\n" \
  -H "Content-Type: application/json" \
  -d '{"input":"2 3\n","expected_output":"5\n","is_sample":true}' \
  "$BASE/api/admin/problems/$PROBLEM_ID/test-cases"
```

## Known Local Environment Notes

During earlier work:

- Java was available on the machine.
- Global `mvn` was not available, so Maven Wrapper was added.
- Docker was not available in this environment at the time, so Docker Compose and live PostgreSQL tests could not be run here.
- The Maven build was verified after the partial Phase 3 additions with `./mvnw -B -ntp clean verify`.

Latest known build status:

```sh
./mvnw -B -ntp clean verify
```

Result: successful.

## Recommended Next Step

Continue Phase 3:

1. Finish `/api/submissions`.
2. Implement Java-only Docker judge service using `eclipse-temurin:21-jdk`.
3. Compile `Main.java` in a container.
4. Run a new container per test case.
5. Enforce `--network=none`, memory limit, CPU limit, PID limit, and timeout.
6. Store the submission result.
7. Return safe per-test-case pass/fail breakdown.
8. Add curl tests for correct answer, wrong answer, and infinite loop timeout.
