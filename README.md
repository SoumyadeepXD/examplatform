# Aegis Shield - Coding Exam Platform

Aegis Shield is a secure, self-hosted LAN coding examination platform designed for university laboratory exams and competitive programming assessments. The system comprises a Spring Boot 3 backend server, a JavaFX 21 student kiosk desktop client, and an isolated Docker-based code execution engine.

---

## Architecture Overview

The platform is organized into three Maven modules:

- **`common`**: Shared module containing DTOs, payload schemas, and core domain enums (`Verdict`, `ViolationType`, `ExamStatus`, `SessionStatus`).
- **`server`**: Spring Boot backend providing REST APIs, Flyway database migrations, an admin management dashboard, WebSocket STOMP brokers, and an asynchronous Docker judging service.
- **`client`**: JavaFX desktop client running on student examination machines with lockdown security, webcam-based proctoring, and a local code editor.

```
+-------------------------------------------------------------+
|                      Admin Dashboard                        |
|  (Thymeleaf Web UI: Exams, Problems, Live Sessions, Footage)|
+------------------------------+------------------------------+
                               | REST / HTTP
                               v
+-------------------------------------------------------------+
|                     Spring Boot Server                      |
|  - REST & WebSocket APIs (STOMP)                            |
|  - Flyway Migrations (PostgreSQL 16)                        |
|  - Asynchronous Judge Queue (Bucket4j Rate Limiting)        |
+--------------+-------------------------------+--------------+
               |                               |
               | Docker CLI Execution          | WebSockets / REST
               v                               v
+------------------------------+ +----------------------------+
|     Docker Sandbox Judge     | |    JavaFX Student Client   |
| - eclipse-temurin:21-jdk     | | - Undecorated Kiosk Window |
| - --network=none             | | - Keyboard Hooks & Lock    |
| - CPU & Memory Limits        | | - Haar Cascade Proctoring  |
| - Stdin / Stdout Verification| | - Live Monaco Code Editor  |
+------------------------------+ +----------------------------+
```

---

## Key Features

### Student Exam Client (`client`)
- **QR Code & ID Authentication**: Fast login by scanning university ID card QR codes via webcam, with manual fallback login.
- **Kiosk Lockdown Mode**:
  - Fullscreen undecorated window pinned always-on-top.
  - Low-level keyboard hook (via JNA on Windows) blocking Windows keys, Alt+Tab, Alt+F4, Alt+Esc, and Ctrl+Esc.
  - Clipboard paste locking and system shortcut consumption.
  - Multi-monitor detection that displays a blocking overlay until secondary displays are detached.
  - Process scanner continuously checking against unauthorized background applications (e.g., Discord, Zoom, AnyDesk, VMs).
- **Automated Computer Vision Proctoring**:
  - Real-time face tracking using OpenCV Haar cascade classifiers running at 2 FPS.
  - Anomaly detection: No face detected (>10s), multiple faces (>2s), and head orientation / gaze diverted (>5s).
  - Pre-incident rolling video buffer capturing lead-up and post-incident frames, compiled to AVI video and automatically transmitted to the server.
- **Integrated Code Editor**:
  - Embedded web-based editor supporting light and dark themes.
  - Periodic background auto-saving of drafts.
- **Live Leaderboard & Clock Synchronization**:
  - STOMP WebSocket connection synchronizing remaining time against server clock.
  - In-exam live standings table with highlighting for the active student.

### Admin Web Dashboard (`server`)
- **Exam Management**: Schedule exams, configure start and end times, and set durations.
- **Problem Authoring**: Add coding problems with statements, constraints, starter templates, and resource limits (time & memory).
- **Test Case Management**: Configure sample and hidden test cases with input and expected output.
- **Student Roster Import**: Bulk enroll students via CSV (`enrollment_no,registration_no,department,course,name`).
- **Live Proctoring Feed**: Auto-polling session monitor displaying live student heartbeats, connection states, and violation logs.
- **Footage Playback**: In-browser video player modal for reviewing recorded anomaly clips uploaded from client workstations.
- **Real-Time Leaderboard**: Live standings calculation with automated tie-breaking (score descending, attempts ascending, submission time ascending).

### Sandboxed Judge Engine (`server`)
- Containerized code execution using `eclipse-temurin:21-jdk`.
- Security isolation with disabled network access (`--network=none`), bounded process limits (`--pids-limit`), and custom memory/CPU allocations.
- Per-test-case time limit enforcement with cleanup of hung processes.
- Automatic evaluation against verdicts: `AC` (Accepted), `WA` (Wrong Answer), `TLE` (Time Limit Exceeded), `MLE` (Memory Limit Exceeded), `CE` (Compile Error), and `RE` (Runtime Error).

---

## Prerequisites

- **Java Development Kit (JDK)**: Version 21 or higher
- **Docker & Docker Compose**: Required for running PostgreSQL and containerized code execution
- **Operating System**: Windows (full kiosk keyboard hook support), macOS, or Linux

---

## Getting Started

### 1. Configure Environment

Copy the sample environment file to `.env`:

```sh
cp .env.example .env
```

Adjust database credentials or network ports if needed. Default values:
- PostgreSQL Host: `localhost:5432`
- Database Name: `coding_exam`
- Database Username: `exam`
- Database Password: `exam`
- Server Port: `8080`

### 2. Start PostgreSQL

Launch the database container using Docker Compose:

```sh
docker compose up -d postgres
```

Database tables and indexes are created automatically on application start via Flyway migrations.

### 3. Build the Application

Build all modules using the included Maven Wrapper:

```sh
./mvnw clean package
```

### 4. Run the Server

Start the Spring Boot backend:

```sh
./mvnw -pl server spring-boot:run
```

Once started, the server is available at `http://localhost:8080`.

- **Health Endpoint**: `http://localhost:8080/api/status`
- **Admin Dashboard**: `http://localhost:8080/admin/login`
  - Default Username: `admin`
  - Default Password: set via `admin.password-hash` in `application.yml` or overridden via environment variables.

### 5. Run the Student Client

Launch the JavaFX desktop client:

```sh
./mvnw -pl client javafx:run
```

---

## Client Configuration

Client options can be customized in `client/src/main/resources/client.properties`:

| Property | Default | Description |
|---|---|---|
| `devMode` | `true` | When `true`, runs as a standard window for development. When `false`, enables full kiosk lockdown mode. |
| `blacklist` | `obs,discord,zoom...` | Comma-separated list of process names monitored by the background scanner. |
| `lockdown.shutdown-enabled` | `false` | When `true`, initiates an operating system shutdown upon hard policy violations. |
| `institution.name` | `IEM-UEM` | Display name for college branding across the client UI. |

---

## QR Code Format

Student ID cards configured for barcode login follow this pipe-delimited schema:

```
<enrollment_no>|<department>|<course>|<registration_no>
```

Example:
```
12024002028219|CSE(AIML)|B.Tech|304202400900914
```

---

## Project Structure

```
.
├── pom.xml
├── compose.yaml
├── .env.example
├── common/
│   ├── pom.xml
│   └── src/main/java/com/clgexam/common/
│       ├── dto/          # Shared request and response records
│       └── model/        # Core domain enums (Verdict, ViolationType, etc.)
├── server/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/clgexam/server/
│       │   ├── config/      # Security, WebSocket, Async, and Judge configs
│       │   ├── domain/      # JPA entities (Exams, Students, Submissions, Violations)
│       │   ├── repository/  # Spring Data JPA repositories
│       │   ├── service/     # Judge execution, leaderboard, proctoring, student services
│       │   └── web/         # REST and Thymeleaf controllers
│       └── resources/
│           ├── application.yml
│           ├── db/migration/  # Flyway SQL migrations (V1 to V4)
│           ├── static/admin/  # Admin CSS and fonts
│           └── templates/admin/  # Thymeleaf admin views
└── client/
    ├── pom.xml
    └── src/main/
        ├── java/com/clgexam/client/
        │   ├── service/  # HTTP client, webcam capture, anomaly detection, STOMP
        │   ├── ui/       # JavaFX views (LoginView, ExamView, LeaderboardView, Theme)
        │   └── util/     # Low-level Windows keyboard hooks via JNA
        └── resources/
            ├── client.properties
            ├── editor/   # Embedded Monaco-style HTML editor
            ├── fonts/    # JetBrains Mono fonts
            └── haarcascade_frontalface_alt.xml # OpenCV cascade model
```

