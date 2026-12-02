# Study OS — Desktop Academic Command Center

**Course:** CS-3004 Software Design and Analysis (SDA) — Final Project  
**Section:** H  
**Team Members:**
- **Muhammad Bilal** (`23I-0595`)
- **Abdullah Nadeem** (`24I-0617`)

---

## 1. Overview

**Study OS** is a desktop-based academic command center built in **Java 21**, **JavaFX 21**, and **Embedded H2 SQL (`MODE=Oracle`) / External Oracle JDBC + HikariCP**, styled in a warm **wooden parchment & scholarly study desk** theme. It unifies course management, instructor & TA office-hour contacts, daily study tasks, semester syllabus tracking, Google Classroom coursework synchronization, one-click native OS workspace launching, live exam urgency countdowns, a unified academic calendar, zero-BLOB file/URL resource pointers, and SQL-aggregated productivity analytics under a strict **3-Layer Architecture** with zero cross-layer violations across both `com.studyos.ui` and `com.studyos.bl`.

![Study OS command dashboard](docs/dashboard.png)

| Subjects & Instructors | Academic Calendar | Exam Countdowns |
|---|---|---|
| ![Subjects and instructors](docs/subjects.png) | ![Academic calendar](docs/calendar.png) | ![Exam countdowns](docs/exams.png) |

---

## 2. Tech Stack & Prerequisites

| Component | Technology / Version |
|---|---|
| Language & Runtime | **Java 21 LTS** (`maven.compiler.release = 21`) |
| Desktop UI | **JavaFX 21.0.2** (`javafx-controls`, `javafx-fxml`, `javafx-maven-plugin`) |
| Default Database (Zero Install) | **H2 2.2.224** in Oracle Compatibility Mode (`jdbc:h2:file:./studyos_data/studyos;MODE=Oracle;DATABASE_TO_UPPER=TRUE`) |
| External Enterprise Database | **Oracle JDBC Thin (`ojdbc11:23.4.0.24.05`)** |
| Connection Pool | **HikariCP 5.1.0** (`SELECT 1 FROM DUAL` handshake validation) |
| Credential Security | **Java Cryptography (`AES/GCM/NoPadding`, 256-bit key)** |

---

## 3. How to Build & Run

### Option A — Run via Maven (`javafx-maven-plugin`)
```bash
mvn clean javafx:run
```

### Option B — Compile Only
```bash
mvn clean compile
```

### Option C — Run Directly from an IDE (IntelliJ IDEA / Eclipse / VS Code)
1. Open the `StudyOS` folder as a **Maven project**.
2. Locate `src/main/java/com/studyos/Launcher.java` (non-`Application` entry point class).
3. Run `Launcher.main(String[] args)` directly — no `--module-path` VM flags or external database installation required.

> **Local data folder:** the app keeps its database, its AES key and your saved settings in `./studyos_data/`, created in the folder you run it from. That folder is in `.gitignore`, so your data and key never get committed.
>
> **Google Classroom is simulated:** the OAuth consent screen and the coursework feed run against a built-in adapter, so no Google account or API key is needed.

> **First-Run Auto-Initialization:** On first launch, `SchemaInitializer` automatically executes `src/main/resources/db/schema.sql` (creating all 10 Oracle-compatible tables) and seeds realistic CS sample data: 4 subjects in muted scholarly inks, 7 polymorphic `AcademicPerson` contacts (4 `Instructor`s in offices `C-102`, `D-503`, `C-214`, `B-108` with consultation hours + 3 `TeachingAssistant`s with lab help-desk hours), daily study tasks, weekly syllabus outlines, 3 upcoming exams across Red/Orange/Green urgency tiers, 2 student workspaces (`SDA Study & Design Setup` and `FAST Exam Prep & Portal`), and sample study files in `./studyos_data/sample_resources/`.

---

## 4. Strict 3-Layer Package Structure

```text
com.studyos
├── Launcher.java                        # Non-Application composition root & bootstrapper
├── ui/                                  # Presentation Layer (Wooden Parchment Theme, Views & Modals)
│   ├── StudyOSApp.java
│   ├── MainShellView.java
│   ├── NavigationRouter.java            # Inter-screen click-through navigation contract
│   ├── DashboardView.java
│   ├── SubjectsAndDirectoryView.java    # Subjects + Instructors & TAs Contact Directory
│   ├── SubjectDetailModal.java          # Course overview modal with instructor hours & jump links
│   ├── TasksView.java                   # Daily Study Tasks
│   ├── TaskEditModal.java               # Full task update & delete modal
│   ├── OutlineTrackerView.java          # Semester Outline + CSV/TXT Bulk Import
│   ├── WorkspaceManagerView.java        # Workspace Builder, Inspector & Single/Full Launcher
│   ├── ExamCountdownView.java           # Live Exam Countdowns + Scope/Edit Popup
│   ├── AcademicCalendarView.java        # Monthly Grid + Day Agenda Popup + Weekly Agenda
│   ├── ResourcePointersView.java        # Study Resources + Broken-Link Relocator
│   ├── SettingsView.java                # Google OAuth, Sync Mode & Database Config
│   ├── GoogleOAuthDialog.java           # Google OAuth 2.0 Consent Modal
│   ├── ClassroomSyncDialog.java         # Classroom Sync Summary Modal
│   └── SessionSummaryDialog.java        # SQL Aggregations, BarChart & .md Export
├── bl/                                  # Pure Business Logic & Domain Layer (Zero UI/SQL/DB/Service Imports)
│   ├── controller/
│   │   ├── AcademicController.java      # Subject cache (SD-01), daily progress (SD-02), Academic CRUD
│   │   ├── WorkspaceController.java
│   │   ├── ClassroomSyncController.java # Google OAuth (SD-10) & Classroom Sync (SD-04)
│   │   ├── SystemConfigController.java  # Database config & schema control (SD-12)
│   │   ├── SubjectChangeListener.java   # GoF Observer interface
│   │   ├── StudyEventBus.java           # Decoupled event bus with injectable UI thread dispatcher
│   │   └── ControllerRegistry.java
│   ├── interfaces/                      # GRASP Protected Variations boundaries
│   │   ├── IStudyRepository.java
│   │   ├── IClassroomSyncAdapter.java
│   │   ├── IOSLauncherService.java
│   │   ├── ITokenEncryptionService.java
│   │   └── IDatabaseConfigService.java
│   └── model/                           # Rich Domain Entities, OOP Hierarchies & DTOs
│       ├── Subject.java, StudyTask.java, SyllabusTopic.java
│       ├── ExamSchedule.java, SubjectResource.java, AcademicCalendar.java
│       ├── ClassroomAssignment.java, GoogleAuthToken.java, StudySession.java
│       ├── DatabaseConfig.java, DatabaseConnectionStatus.java
│       ├── WorkspaceProfile.java, WorkspaceAction.java (abstract)
│       │   ├── AppAction.java, DirectoryAction.java, UrlAction.java
│       ├── AcademicPerson.java (abstract)
│       │   ├── Instructor.java, TeachingAssistant.java, Student.java
│       └── SessionSummaryDTO.java, SyncSummaryDTO.java
├── db/                                  # Persistence Layer (JDBC + HikariCP)
│   ├── OracleDBConnectionManager.java   # GoF Singleton pool + driver/handshake/table checks
│   ├── OracleDatabaseConfigService.java # IDatabaseConfigService adapter
│   ├── OracleStudyRepository.java       # Parameterized PreparedStatement CRUD + Rollback
│   └── SchemaInitializer.java           # Oracle DDL execution & idempotent CS seeding
└── service/                             # External OS, OAuth & Security Adapters
    ├── GoogleClassroomAdapter.java      # Simulated OAuth + Coursework + HTTP 429 / Offline
    ├── NativeOSLauncher.java            # Real ProcessBuilder + Desktop.open() / .browse()
    └── TokenEncryptionService.java      # Real 256-bit AES-GCM ITokenEncryptionService
```

**Strict Dependency Guarantee:**
- `com.studyos.ui` has **zero** imports from `java.sql.*`, `javax.sql.*`, `com.studyos.db.*`, `com.studyos.service.*`, or `com.studyos.bl.interfaces.*`.
- `com.studyos.bl` has **zero** imports from `javafx.*`, `java.sql.*`, `javax.sql.*`, `com.studyos.ui.*`, `com.studyos.db.*`, or `com.studyos.service.*`.

---

## 5. All 12 Use Cases — Quick Walkthrough Guide

| ID | Use Case | Screen / Action | Key Verification Points |
|---|---|---|---|
| **UC-01** | Manage Academic Subjects & Contacts | `Subjects & Instructors` | Add/Edit/Delete color-coded subject cards with `subjectCache` & unique `COURSE_CODE` check; manage polymorphic `Instructor` and `TeachingAssistant` contacts (`ACADEMIC_CONTACTS`) with office numbers, consultation hours, contact card popup, and Copy Email. |
| **UC-02** | Manage Daily Tasks | `Command Dashboard` & `Daily Study Tasks` | Inline blank-title validation, `recalculateDailyProgress()`, `PENDING <-> COMPLETED` toggle with strike-through text, full Edit/Delete task modal, and red `OVERDUE` warning badges. |
| **UC-03** | Track Semester Outline Progress | `Semester Outlines` | Subject selector, week-grouped `Accordion`, animated `ProgressBar`, Add Topic, plus `Bulk Import CSV / TXT...` (`./studyos_data/sample_resources/SDA_Bulk_Weeks7to10.csv`) with preview modal. |
| **UC-04** | Synchronize Google Classroom Assignments | Top Bar `Sync Classroom` | Runs on background `javafx.concurrent.Task`, prompts UC-10 if disconnected, upserts coursework into `CLASSROOM_ASSIGNMENTS`, supports `HTTP 429` exponential backoff retry and `Offline` simulation modes in `Settings`. |
| **UC-05** | Configure Study Workspace | `Study Workspaces` (Right Panel) | Native `FileChooser` (Apps + CLI args), `DirectoryChooser` (Folders), validated HTTP/HTTPS URLs; blocks saving with zero actions. |
| **UC-06** | Launch Study Workspace | `Study Workspaces` / `Dashboard` -> `Launch` | Concurrent execution of polymorphic `WorkspaceAction` items via `ExecutorService` (`ProcessBuilder`, `Desktop.open()`, `Desktop.browse()`), single-action test click, activates live top-bar focus timer. |
| **UC-07** | Track Exam Countdowns | `Exam Countdowns` | Rejects past dates with inline error; live 1-second `Timeline` countdown (`Xd XXh XXm`) with `GREEN` (>14d), `ORANGE` (7–14d), `RED` (<7d), and `TODAY` (<=0) badges + click-to-edit/complete/delete modal. |
| **UC-08** | View Academic Calendar | `Academic Calendar` | Custom `GridPane` `YearMonth` monthly calendar + Day Agenda popup (with quick task add) + `Weekly Agenda` toggle unifying tasks, Classroom items, and exams; multi-subject filter checkboxes. |
| **UC-09** | Organize Subject Resource Pointers | `Study Resources` | Categorized cards (`Textbooks`, `Lecture Slides`, `Web References`, `Lab Notes`), `verifyDiskReadability()` check with `BROKEN LINK` warning badge, one-click open or `Relocate...` repair modal. |
| **UC-10** | Authenticate Google Account | `Settings & Database` -> `Connect Google Account` | Handled by `ClassroomSyncController` + `ITokenEncryptionService`: simulated Google OAuth 2.0 consent modal (`Allow` / `Deny`), exchanges auth code for `GoogleAuthToken`, encrypts refresh token with AES-256 to `./studyos_data/google_oauth.properties`, shows `Connected: student@nu.edu.pk`. |
| **UC-11** | Generate Study Session Summary | Top Bar `View Daily Summary` / `End Study Session` | Executes SQL `COUNT` and `SUM` queries, computes productivity score & 48-hour deadline alerts, renders JavaFX `BarChart`, persists to `STUDY_SESSIONS`, exports formatted `.md` report via `FileChooser`. |
| **UC-12** | Configure Database Connection | `Settings & Database` | Toggle between Embedded H2 (`MODE=Oracle`) and External Oracle (`Host`, `Port`, `SID/Service`, `Username`, masked `Password`), `Test Connection` (`loadOracleDriver` + `testHandshake` `SELECT 1 FROM DUAL` + `verifySchemaTables`), `Initialize Schema`, and AES-256 encrypted `db_config.properties`. |

---

## 6. Team and Responsibilities (Section H)

### Member 1 — Muhammad Bilal (`23I-0595`)
- **Architectural & Core Academic Domain Lead (UC-01, UC-02, UC-03, UC-07, UC-08, UC-09):**
  - Strict 3-layer separation (`ui` -> `AcademicController` -> `IStudyRepository` -> `OracleStudyRepository`).
  - OOP Inheritance & Polymorphism in the `AcademicPerson` hierarchy (`Instructor`, `TeachingAssistant`, `Student`) and GRASP Information Expert / Creator in `Subject`, `StudyTask`, `SyllabusTopic`, `ExamSchedule`, `AcademicCalendar`, and `SubjectResource`.
  - Live demo of Subject CRUD (`subjectCache`), Instructors & TAs Contact Directory, Daily Tasks (`recalculateDailyProgress()`), Semester Outline CSV Bulk Import, Exam Countdown urgency badges, Academic Calendar, and Broken Resource Pointer relocation.

### Member 2 — Abdullah Nadeem (`24I-0617`)
- **Systems Integration, Persistence & Patterns Lead (UC-04, UC-05, UC-06, UC-10, UC-11, UC-12):**
  - GoF Singleton (`OracleDBConnectionManager` + HikariCP), Factory Method (`WorkspaceProfile.createAction`), Strategy/Command (`WorkspaceAction` -> `AppAction`, `DirectoryAction`, `UrlAction`), Adapter (`GoogleClassroomAdapter`, `NativeOSLauncher`, `OracleDatabaseConfigService`), and Pure Fabrication (`TokenEncryptionService`, `OracleStudyRepository`).
  - Live demo of Google OAuth AES-256 token persistence, background Classroom sync with HTTP 429 exponential backoff, Workspace configuration & concurrent OS launching via `ExecutorService`, SQL `COUNT`/`SUM` Session Summary + Markdown export, and `SELECT 1 FROM DUAL` Oracle/H2 connection testing.

---

## 7. Design Diagrams

| Diagram | File |
|---|---|
| Use case diagram (all 12 use cases and the external actors) | [docs/use-case-diagram.png](docs/use-case-diagram.png) |
| Domain model | [docs/domain-model.png](docs/domain-model.png) |
| Design class diagram | [docs/design-class-diagram.png](docs/design-class-diagram.png) |

The GRASP and GoF pattern mapping is in [ARCHITECTURE_AND_PATTERNS.md](ARCHITECTURE_AND_PATTERNS.md).

---

## 8. Verification

`Launcher` has a built-in self-check that needs no window:

```bash
mvn clean compile
mvn exec:java -Dexec.mainClass=com.studyos.Launcher -Dexec.args=--verify-headless
```

It tests the database connection and all 10 tables, the seed data, simulated Google sign-in, a Classroom sync through the HTTP 429 retry path, and the session statistics queries, then prints a summary. `src/test/java/com/studyos/tools/Screenshots.java` regenerates the images in `docs/`.

---

## 9. Changes Since Submission

- **Sample contacts:** the seeded instructors and TAs now use made-up names and `example.edu` emails instead of real faculty and student addresses.
- **Logging:** HikariCP pulled in `slf4j-api` 1.7, which can't find `slf4j-simple` 2.x, so every log message (errors included) was silently dropped. The build now pins `slf4j-api` 2.0.12.
- **Repository hygiene:** the local `studyos_data/` folder (database, AES key, saved credentials) is excluded from the repository; the app recreates it on first run.
