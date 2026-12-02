# Study OS — Software Architecture, GRASP Principles & GoF Design Patterns

**Course:** CS-3004 Software Design and Analysis (SDA)  
**Section:** H  
**Authors:** Muhammad Bilal (`23I-0595`) & Abdullah Nadeem (`24I-0617`)

---

## 1. Layered Architectural Design

Study OS enforces a strict **3-Layer Architecture** with **100% Unidirectional Dependency Inversion** across presentation, business logic, persistence, and operating-system boundaries:

```mermaid
flowchart TD
    Launcher["com.studyos.Launcher\n(Composition Root)"]
    UI["Presentation Layer\ncom.studyos.ui\n(JavaFX Views, Modals, NavigationRouter, CSS)"]
    CTRL["Application Controller Layer\ncom.studyos.bl.controller\n(GRASP Controllers + Decoupled StudyEventBus)"]
    MODEL["Domain Model Layer\ncom.studyos.bl.model\n(Entities, AcademicPerson & WorkspaceAction Hierarchies, DTOs)"]
    IFACE["Protected Variations Interfaces\ncom.studyos.bl.interfaces\n(IStudyRepository, IClassroomSyncAdapter, IOSLauncherService,\nITokenEncryptionService, IDatabaseConfigService)"]
    DB["Persistence Layer\ncom.studyos.db\n(OracleDBConnectionManager, OracleDatabaseConfigService,\nOracleStudyRepository, SchemaInitializer)"]
    SVC["External Service Layer\ncom.studyos.service\n(GoogleClassroomAdapter, NativeOSLauncher, TokenEncryptionService)"]

    Launcher --> UI
    Launcher --> CTRL
    Launcher --> DB
    Launcher --> SVC
    UI --> CTRL
    UI --> MODEL
    CTRL --> MODEL
    CTRL --> IFACE
    DB -. implements .-> IFACE
    DB --> MODEL
    SVC -. implements .-> IFACE
    SVC --> MODEL
```

### Layer Boundary Rules Enforced
1. **`com.studyos.ui` (Presentation):** Imports **only** `com.studyos.bl.controller.*`, `com.studyos.bl.model.*`, `javafx.*`, and standard `java.*` packages. Zero `java.sql.*`, JDBC, `com.studyos.db.*`, `com.studyos.service.*`, or `com.studyos.bl.interfaces.*` imports exist in `ui`.
2. **`com.studyos.bl` (Pure Business Logic & Domain):** Zero imports from `javafx.*`, `java.sql.*`, `javax.sql.*`, `com.studyos.ui.*`, `com.studyos.db.*`, or `com.studyos.service.*`. Even UI thread marshalling in `StudyEventBus` is inverted via an injected `Consumer<Runnable> uiThreadDispatcher`.
3. **`com.studyos.db` & `com.studyos.service` (Infrastructure & Adapters):** Implement `IStudyRepository`, `IDatabaseConfigService`, `IClassroomSyncAdapter`, `IOSLauncherService`, and `ITokenEncryptionService` using HikariCP, parameterized `PreparedStatement`s with transaction rollback, `ProcessBuilder`, `java.awt.Desktop`, and 256-bit `AES/GCM/NoPadding`.

---

## 2. Core OOP Pillars in Domain Design

| OOP Pillar | Implementation in Study OS |
|---|---|
| **Encapsulation** | Private/protected state in all domain models (`Subject`, `StudyTask`, `ExamSchedule`, `GoogleAuthToken`, `AcademicPerson`), invariant checks (unique `COURSE_CODE`, future-date enforcement in `Subject.scheduleExam`, non-empty workspace action validation, `@` email & office checks). |
| **Abstraction** | Abstract base classes `AcademicPerson` and `WorkspaceAction`, plus domain contracts `IStudyRepository`, `IClassroomSyncAdapter`, `IOSLauncherService`, `ITokenEncryptionService`, and `IDatabaseConfigService`. |
| **Inheritance** | `Instructor`, `TeachingAssistant`, and `Student` extend `AcademicPerson`; `AppAction`, `DirectoryAction`, and `UrlAction` extend `WorkspaceAction`. |
| **Polymorphism** | Runtime dispatch of `getRoleCategory()`, `getLocationSummary()`, and `getContactCardText()` across `Instructor`, `TeachingAssistant`, and `Student`; concurrent polymorphic execution of `action.execute(IOSLauncherService)` and `action.validateTarget()` across `WorkspaceAction` subtypes. |

### `AcademicPerson` Polymorphic Hierarchy
- **`Instructor extends AcademicPerson`**: Adds `designation` (`Professor`, `Associate Professor`, `Assistant Professor`, `Lecturer`), formatting faculty office consultation summaries (`"Office C-102 • Mon & Wed 11:30–13:00"`) and academic contact cards.
- **`TeachingAssistant extends AcademicPerson`**: Adds `assignedLab` (`"CS-3004 — Software Design Lab"`), formatting lab help-desk summaries (`"Room C-204 (CS-3004 — Software Design Lab) • Mon & Wed 15:30–17:00"`) and TA contact cards.
- **`Student extends AcademicPerson`**: Adds `rollNumber` and `semester`, exposing `getAcademicEmail()` delegated to `AcademicPerson.getEmail()`.

---

## 3. GRASP Principles Traceability Matrix

| GRASP Principle | Classes & Methods | Design Rationale |
|---|---|---|
| **Information Expert** | `Subject.calculateOutlineProgress()`, `ExamSchedule.computeRemainingDuration()`, `ExamSchedule.determineUrgencyLevel()`, `AcademicCalendar.plotEntries()`, `AcademicCalendar.getChronologicalSchedule()`, `StudySession.calculateProductivityScore()`, `StudySession.toMarkdownSummary()`, `SubjectResource.verifyDiskReadability()` | Assigns computation to the domain class that owns the required attributes rather than scattering logic across UI views. |
| **Creator** | `Subject.addTopic(week, title, desc)`, `Subject.scheduleExam(type, dt, scope)`, `WorkspaceProfile.createAction(type, target, args)` | `Subject` aggregates `SyllabusTopic` and `ExamSchedule`; `WorkspaceProfile` aggregates and constructs `WorkspaceAction` instances. |
| **Controller** | `AcademicController` (`updateSubjectCache()`, `recalculateDailyProgress()`), `WorkspaceController`, `ClassroomSyncController`, `SystemConfigController` | Non-UI use-case controllers receive system events from JavaFX views and coordinate domain & repository operations. |
| **Polymorphism** | `WorkspaceAction` (`AppAction`, `DirectoryAction`, `UrlAction`), `AcademicPerson` (`Instructor`, `TeachingAssistant`, `Student`) | Replaces conditional `if/else` type-switching with overridden behavior for OS launching, target validation, and academic contact card formatting. |
| **Pure Fabrication** | `OracleDBConnectionManager`, `OracleDatabaseConfigService`, `OracleStudyRepository`, `SchemaInitializer`, `TokenEncryptionService` | Behavioral infrastructure classes invented outside the problem domain to keep domain models free of SQL and cryptography concerns, preserving High Cohesion. |
| **Indirection** | `GoogleClassroomAdapter`, `NativeOSLauncher`, `OracleDatabaseConfigService`, `StudyEventBus` | Decouples business logic from Google Classroom OAuth details, OS-specific `ProcessBuilder`/`Desktop` APIs, JDBC pool internals, and JavaFX `Platform.runLater`. |
| **Protected Variations** | `IStudyRepository`, `IClassroomSyncAdapter`, `IOSLauncherService`, `ITokenEncryptionService`, `IDatabaseConfigService` | Shields `bl` and `ui` from database engine swaps (Embedded H2 Oracle Mode vs. Live External Oracle), Google API changes, encryption storage details, and OS differences. |
| **Low Coupling & High Cohesion** | Pure Java `com.studyos.bl` + single-responsibility adapters/repositories | Neither UI changes nor JDBC driver swaps require modifying business logic or domain models. |

---

## 4. Gang of Four (GoF) Design Patterns

| GoF Pattern | Category | Implementation | Purpose |
|---|---|---|---|
| **Singleton** | Creational | `OracleDBConnectionManager.getInstance()` | Guarantees a single thread-safe `HikariDataSource` connection pool across the desktop session, exposing `loadOracleDriver`, `testHandshake` (`SELECT 1 FROM DUAL`), and `verifySchemaTables` for SD-12. |
| **Factory Method** | Creational | `WorkspaceProfile.createAction(type, target, args)` | Encapsulates instantiation of concrete `AppAction`, `DirectoryAction`, and `UrlAction` objects from user inputs and JDBC hydration. |
| **Adapter** | Structural | `GoogleClassroomAdapter` (`IClassroomSyncAdapter`), `NativeOSLauncher` (`IOSLauncherService`), `OracleDatabaseConfigService` (`IDatabaseConfigService`) | Adapts OAuth/Classroom payloads, `ProcessBuilder`/`Desktop` OS calls, and HikariCP/DDL initialization to clean domain interfaces. |
| **Strategy / Command** | Behavioral | `WorkspaceAction` + `AppAction`, `DirectoryAction`, `UrlAction` | Encapsulates heterogeneous OS launch commands as executable objects dispatched concurrently on an `ExecutorService` thread pool. |
| **Observer** | Behavioral | `SubjectChangeListener` + `StudyEventBus` | Broadcasts data, OAuth, and database state changes via an injected UI thread dispatcher (`Platform.runLater` in JavaFX, synchronous `Runnable::run` in headless verification) to refresh views automatically. |

---

## 5. Use Case to Architecture Mapping (SD-01 through SD-12)

| Use Case | Primary UI View / Modal | Controller | Domain Models | Persistence / Service | Owner (Demo Split) |
|---|---|---|---|---|---|
| **UC-01** Manage Subjects & Contacts | `SubjectsAndDirectoryView`, `SubjectDetailModal` | `AcademicController` (`subjectCache`, `updateSubjectCache`) | `Subject`, `AcademicPerson`, `Instructor`, `TeachingAssistant` | `OracleStudyRepository` (`SUBJECTS`, `ACADEMIC_CONTACTS`) | Muhammad Bilal (`23I-0595`) |
| **UC-02** Manage Daily Tasks | `DashboardView`, `TasksView`, `TaskEditModal` | `AcademicController` (`recalculateDailyProgress`) | `StudyTask`, `TaskPriority`, `TaskStatus` | `OracleStudyRepository` (`STUDY_TASKS`) | Muhammad Bilal (`23I-0595`) |
| **UC-03** Track Semester Outline | `OutlineTrackerView` | `AcademicController` | `Subject`, `SyllabusTopic`, `TopicStatus` | `OracleStudyRepository` (`SEMESTER_OUTLINES`) | Muhammad Bilal (`23I-0595`) |
| **UC-04** Sync Google Classroom | `MainShellView`, `ClassroomSyncDialog` | `ClassroomSyncController` | `ClassroomAssignment`, `ClassroomCourseDTO`, `SyncSummaryDTO` | `GoogleClassroomAdapter`, `OracleStudyRepository` (`CLASSROOM_ASSIGNMENTS`) | Abdullah Nadeem (`24I-0617`) |
| **UC-05** Configure Workspace | `WorkspaceManagerView` | `WorkspaceController` | `WorkspaceProfile`, `WorkspaceAction` subclasses | `OracleStudyRepository` (`WORKSPACE_PROFILES`, `WORKSPACE_ACTIONS`) | Abdullah Nadeem (`24I-0617`) |
| **UC-06** Launch Workspace | `WorkspaceManagerView`, `DashboardView` | `WorkspaceController` | `WorkspaceProfile`, `StudySession`, `AppAction`, `DirectoryAction`, `UrlAction` | `NativeOSLauncher` (`ProcessBuilder`, `Desktop`) | Abdullah Nadeem (`24I-0617`) |
| **UC-07** Track Exam Countdowns | `ExamCountdownView` | `AcademicController` | `ExamSchedule`, `UrgencyLevel` | `OracleStudyRepository` (`EXAM_SCHEDULE`) | Muhammad Bilal (`23I-0595`) |
| **UC-08** View Academic Calendar | `AcademicCalendarView` | `AcademicController` | `AcademicCalendar`, `CalendarEntry`, `CalendarViewMode` | `OracleStudyRepository` (`STUDY_TASKS`, `CLASSROOM_ASSIGNMENTS`, `EXAM_SCHEDULE`) | Muhammad Bilal (`23I-0595`) |
| **UC-09** Subject Resource Pointers | `ResourcePointersView` | `AcademicController` | `SubjectResource` | `OracleStudyRepository` (`SUBJECT_RESOURCES`), `NativeOSLauncher` | Muhammad Bilal (`23I-0595`) |
| **UC-10** Authenticate Google Account | `SettingsView`, `GoogleOAuthDialog` | `ClassroomSyncController` | `GoogleAuthToken` | `GoogleClassroomAdapter`, `TokenEncryptionService` (`ITokenEncryptionService`) | Abdullah Nadeem (`24I-0617`) |
| **UC-11** Study Session Summary | `SessionSummaryDialog` | `WorkspaceController` | `StudySession`, `SessionSummaryDTO` | `OracleStudyRepository` (`STUDY_SESSIONS`, SQL `COUNT`/`SUM`) | Abdullah Nadeem (`24I-0617`) |
| **UC-12** Configure Database Connection | `SettingsView` | `SystemConfigController` | `DatabaseConfig`, `DatabaseConnectionStatus` | `OracleDatabaseConfigService`, `OracleDBConnectionManager` (`loadOracleDriver`, `testHandshake`, `verifySchemaTables`), `SchemaInitializer`, `TokenEncryptionService` | Abdullah Nadeem (`24I-0617`) |
