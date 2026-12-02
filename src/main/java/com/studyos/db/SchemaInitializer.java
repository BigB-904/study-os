package com.studyos.db;

import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.Instructor;
import com.studyos.bl.model.StudySession;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import com.studyos.bl.model.SyllabusTopic;
import com.studyos.bl.model.TaskPriority;
import com.studyos.bl.model.TaskStatus;
import com.studyos.bl.model.TeachingAssistant;
import com.studyos.bl.model.TopicStatus;
import com.studyos.bl.model.WorkspaceProfile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SchemaInitializer {
    private final OracleDBConnectionManager connectionManager;

    public SchemaInitializer() {
        this(OracleDBConnectionManager.getInstance());
    }

    public SchemaInitializer(OracleDBConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    public void initializeAndSeed(IStudyRepository repository) {
        initializeSchemaOnly();
        if (isSubjectsTableEmpty()) {
            seedSampleAcademicData(repository);
        }
    }

    public int initializeSchemaOnly() {
        String ddlScript = readSchemaResource();
        String[] statements = ddlScript.split(";");
        int createdOrVerified = 0;

        try (Connection conn = connectionManager.getConnection()) {
            for (String raw : statements) {
                String sql = raw.trim();
                if (sql.isEmpty()) {
                    continue;
                }
                String tableName = extractTableName(sql);
                if (tableName != null && tableExists(conn, tableName)) {
                    createdOrVerified++;
                    continue;
                }
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute(sql);
                    createdOrVerified++;
                } catch (SQLException ex) {
                    if (ex.getErrorCode() == 955 || ex.getErrorCode() == 42101) {
                        createdOrVerified++;
                    } else {
                        throw ex;
                    }
                }
            }
            return createdOrVerified;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to initialize database schema: " + ex.getMessage(), ex);
        }
    }

    private boolean tableExists(Connection conn, String tableName) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, null, tableName.toUpperCase(), new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private String extractTableName(String createSql) {
        String upper = createSql.toUpperCase().replaceAll("\\s+", " ").trim();
        String prefix = "CREATE TABLE ";
        if (!upper.startsWith(prefix)) {
            return null;
        }
        String rest = upper.substring(prefix.length()).trim();
        int parenIdx = rest.indexOf('(');
        int spaceIdx = rest.indexOf(' ');
        int end = parenIdx >= 0 && spaceIdx >= 0 ? Math.min(parenIdx, spaceIdx) : Math.max(parenIdx, spaceIdx);
        return end > 0 ? rest.substring(0, end).trim() : null;
    }

    private boolean isSubjectsTableEmpty() {
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM SUBJECTS");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 0;
        } catch (SQLException ex) {
            return false;
        }
    }

    private String readSchemaResource() {
        try (InputStream in = getClass().getResourceAsStream("/db/schema.sql")) {
            if (in == null) {
                throw new IllegalStateException("Missing /db/schema.sql on classpath.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read /db/schema.sql.", ex);
        }
    }

    private void seedSampleAcademicData(IStudyRepository repo) {
        Path sampleDir = createSampleStudyFiles();

        AcademicPerson instSda = repo.saveAcademicContact(new Instructor(
                0, "Dr. Sara Malik", "sara.malik@example.edu", "Software Engineering",
                "C-102", "Mon & Wed 11:30–13:00", "Professor"
        ));
        AcademicPerson instDb = repo.saveAcademicContact(new Instructor(
                0, "Dr. Imran Shah", "imran.shah@example.edu", "Computer Science",
                "D-503", "Tue & Thu 10:00–11:30", "Associate Professor"
        ));
        AcademicPerson instOs = repo.saveAcademicContact(new Instructor(
                0, "Dr. Faisal Qureshi", "faisal.qureshi@example.edu", "Systems & Networks",
                "C-214", "Mon & Wed 14:00–15:30", "Professor"
        ));
        AcademicPerson instToa = repo.saveAcademicContact(new Instructor(
                0, "Dr. Hina Javed", "hina.javed@example.edu", "Computer Science",
                "B-108", "Tue & Fri 11:30–13:00", "Assistant Professor"
        ));

        repo.saveAcademicContact(new TeachingAssistant(
                0, "Ali Hassan", "ali.hassan@example.edu", "Software Engineering",
                "C-204", "Mon & Wed 15:30–17:00", "CS-3004 — Software Design Lab"
        ));
        repo.saveAcademicContact(new TeachingAssistant(
                0, "Zara Ahmed", "zara.ahmed@example.edu", "Computer Science",
                "D-401", "Tue & Thu 14:00–16:00", "CS-2005 — Database Systems Lab"
        ));
        repo.saveAcademicContact(new TeachingAssistant(
                0, "Omar Farooq", "omar.farooq@example.edu", "Systems & Networks",
                "C-309", "Fri 14:00–16:30", "CS-3009 — Operating Systems Lab"
        ));

        Subject sda = repo.saveSubject(new Subject(0, "CS-3004", "Software Design & Analysis", 3, "#7C4D33", instSda.getPersonId()));
        Subject db = repo.saveSubject(new Subject(0, "CS-2005", "Database Systems", 4, "#4A6B4E", instDb.getPersonId()));
        Subject os = repo.saveSubject(new Subject(0, "CS-3009", "Operating Systems", 4, "#3B5B76", instOs.getPersonId()));
        Subject toa = repo.saveSubject(new Subject(0, "CS-3005", "Theory of Automata", 3, "#9A5B25", instToa.getPersonId()));

        List<SyllabusTopic> topics = new ArrayList<>();
        topics.add(new SyllabusTopic(0, sda.getSubjectId(), 1, "Domain Modeling & Conceptual Classes",
                "Identifying conceptual classes, associations, and attributes from use case narratives.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, sda.getSubjectId(), 2, "System Sequence Diagrams & Operation Contracts",
                "Defining system events, actor boundaries, and post-conditions.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, sda.getSubjectId(), 3, "GRASP Core Principles",
                "Information Expert, Creator, Controller, Low Coupling, and High Cohesion.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, sda.getSubjectId(), 4, "GRASP Advanced: Polymorphism & Protected Variations",
                "Pure Fabrication, Indirection, and shielding volatility behind interfaces.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, sda.getSubjectId(), 5, "GoF Creational & Structural Patterns",
                "Singleton, Factory Method, Adapter, and Facade in layered architectures.", TopicStatus.UNCOVERED));
        topics.add(new SyllabusTopic(0, sda.getSubjectId(), 6, "GoF Behavioral Patterns & Clean Architecture",
                "Strategy, Command, and Observer event dispatch in desktop layered apps.", TopicStatus.UNCOVERED));

        topics.add(new SyllabusTopic(0, db.getSubjectId(), 1, "Relational Algebra & Tuple Calculus",
                "Selection, projection, natural joins, and division operators.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, db.getSubjectId(), 2, "Functional Dependencies & BCNF Normalization",
                "Armstrong's axioms, canonical cover, 3NF and BCNF lossless decompositions.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, db.getSubjectId(), 3, "Oracle SQL DDL, Constraints & Aggregations",
                "Foreign key cascades, GROUP BY, HAVING, and analytical subqueries.", TopicStatus.UNCOVERED));
        topics.add(new SyllabusTopic(0, db.getSubjectId(), 4, "ACID Transactions, Locking & JDBC Connection Pooling",
                "Isolation levels, HikariCP pooling, and PreparedStatement security.", TopicStatus.UNCOVERED));

        topics.add(new SyllabusTopic(0, os.getSubjectId(), 1, "Processes, PCB & System Calls",
                "Context switching, fork/exec lifecycle, and ProcessBuilder IPC.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, os.getSubjectId(), 2, "CPU Scheduling & Multithreading",
                "CFS, MLFQ, thread pools, and concurrent task execution.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, os.getSubjectId(), 3, "Mutexes, Semaphores & Deadlock Avoidance",
                "Producer-consumer synchronization and Banker's algorithm.", TopicStatus.UNCOVERED));

        topics.add(new SyllabusTopic(0, toa.getSubjectId(), 1, "Deterministic & Non-Deterministic Finite Automata",
                "Subset construction, Kleene's theorem, and regular expressions.", TopicStatus.COMPLETED));
        topics.add(new SyllabusTopic(0, toa.getSubjectId(), 2, "Pumping Lemma & Context-Free Grammars",
                "Chomsky Normal Form and ambiguity resolution.", TopicStatus.UNCOVERED));
        topics.add(new SyllabusTopic(0, toa.getSubjectId(), 3, "Pushdown Automata & Turing Machines",
                "Church-Turing thesis and decidability reductions.", TopicStatus.UNCOVERED));
        repo.batchSaveTopics(topics);

        LocalDate today = LocalDate.now();
        repo.saveTask(new StudyTask(0, sda.getSubjectId(),
                "Finalize GRASP & GoF traceability matrix for Study OS defense",
                TaskPriority.HIGH, today, TaskStatus.PENDING));
        repo.saveTask(new StudyTask(0, sda.getSubjectId(),
                "Verify strict 3-layer separation across UI, BL, and DB packages",
                TaskPriority.HIGH, today, TaskStatus.COMPLETED));
        repo.saveTask(new StudyTask(0, db.getSubjectId(),
                "Write Oracle PreparedStatement rollback unit checks",
                TaskPriority.MEDIUM, today.plusDays(1), TaskStatus.PENDING));
        repo.saveTask(new StudyTask(0, os.getSubjectId(),
                "Review POSIX semaphore deadlock trace from Week 3 lecture",
                TaskPriority.HIGH, today.minusDays(2), TaskStatus.OVERDUE));
        repo.saveTask(new StudyTask(0, toa.getSubjectId(),
                "Solve 5 CFG-to-PDA conversion exercises",
                TaskPriority.LOW, today.plusDays(3), TaskStatus.COMPLETED));

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        repo.saveExam(new ExamSchedule(0, sda.getSubjectId(), "Sessional II Exam",
                now.plusDays(3).withHour(10).withMinute(0),
                "Weeks 1–6: Domain Models, SSDs, GRASP & GoF Design Patterns", false));
        repo.saveExam(new ExamSchedule(0, db.getSubjectId(), "Midterm Practical & SQL Viva",
                now.plusDays(10).withHour(14).withMinute(0),
                "BCNF Normalization, Oracle Joins, Aggregations & Transactions", false));
        repo.saveExam(new ExamSchedule(0, os.getSubjectId(), "Final Comprehensive Exam",
                now.plusDays(21).withHour(9).withMinute(0),
                "Process Scheduling, Concurrency, Virtual Memory & File Systems", false));

        Path sdaGuide = sampleDir.resolve("SDA_GRASP_GoF_Notes.md").toAbsolutePath().normalize();
        Path sqlRef = sampleDir.resolve("Oracle_SQL_QuickReference.txt").toAbsolutePath().normalize();
        Path osNotes = sampleDir.resolve("OS_Concurrency_CheatSheet.md").toAbsolutePath().normalize();
        Path missingPdf = sampleDir.resolve("Missing_Midterm_PastPaper_2025.pdf").toAbsolutePath().normalize();

        repo.saveResource(new SubjectResource(0, sda.getSubjectId(),
                "Applying UML & Patterns — GRASP/GoF Summary Notes", "Lecture Slides",
                sdaGuide.toString(), "MD"));
        repo.saveResource(new SubjectResource(0, sda.getSubjectId(),
                "OpenJFX 21 Official API Documentation", "Web References",
                "https://openjfx.io/javadoc/21/", "URL"));
        repo.saveResource(new SubjectResource(0, sda.getSubjectId(),
                "Archived Midterm Past Paper (Moved File Demo)", "Textbooks",
                missingPdf.toString(), "PDF"));
        repo.saveResource(new SubjectResource(0, db.getSubjectId(),
                "Oracle SQL & H2 Compatibility Lab Reference", "Lab Notes",
                sqlRef.toString(), "TXT"));
        repo.saveResource(new SubjectResource(0, os.getSubjectId(),
                "Concurrency & ProcessBuilder Notes", "Lab Notes",
                osNotes.toString(), "MD"));

        WorkspaceProfile sdaWorkspace = new WorkspaceProfile(0, sda.getSubjectId(),
                "SDA Study & Design Setup", now.minusDays(4));
        sdaWorkspace.createAction("DIRECTORY", sampleDir.toAbsolutePath().normalize().toString(), null);
        sdaWorkspace.createAction("URL", "https://classroom.google.com", null);
        sdaWorkspace.createAction("URL", "https://github.com", null);
        Path notepad = Paths.get("C:\\Windows\\System32\\notepad.exe");
        if (Files.exists(notepad)) {
            sdaWorkspace.createAction("APP", notepad.toString(), "\"" + sdaGuide + "\"");
        }
        WorkspaceProfile savedWs = repo.saveWorkspace(sdaWorkspace);

        WorkspaceProfile examPrepWorkspace = new WorkspaceProfile(0, db.getSubjectId(),
                "FAST Exam Prep & Portal", now.minusDays(2));
        examPrepWorkspace.createAction("DIRECTORY", sampleDir.toAbsolutePath().normalize().toString(), null);
        examPrepWorkspace.createAction("URL", "https://flexstudent.nu.edu.pk", null);
        examPrepWorkspace.createAction("URL", "https://www.geeksforgeeks.org/software-engineering/", null);
        repo.saveWorkspace(examPrepWorkspace);

        StudySession seedSession = new StudySession(
                0,
                savedWs.getWorkspaceId(),
                now.minusHours(3),
                now.minusHours(2).minusMinutes(15),
                45L,
                2,
                65.0,
                "Completed GRASP Protected Variations & Singleton HikariCP pool review."
        );
        repo.saveSession(seedSession);
    }

    private Path createSampleStudyFiles() {
        Path dir = Paths.get("./studyos_data/sample_resources");
        try {
            Files.createDirectories(dir);
            Path sdaFile = dir.resolve("SDA_GRASP_GoF_Notes.md");
            Files.writeString(sdaFile,
                    "# CS-3004 Software Design & Analysis — Quick Study Notes\n\n"
                            + "## GRASP Principles Applied in Study OS\n"
                            + "- **Information Expert:** Subject.calculateOutlineProgress(), ExamSchedule.determineUrgencyLevel(), StudySession.calculateProductivityScore()\n"
                            + "- **Creator:** Subject.addTopic(), Subject.scheduleExam(), WorkspaceProfile.createAction()\n"
                            + "- **Controller:** AcademicController, WorkspaceController, ClassroomSyncController, SystemConfigController\n"
                            + "- **Polymorphism:** AcademicPerson -> Instructor/TeachingAssistant/Student; WorkspaceAction -> AppAction/DirectoryAction/UrlAction\n"
                            + "- **Pure Fabrication:** OracleDBConnectionManager, OracleStudyRepository, TokenEncryptionService\n"
                            + "- **Indirection & Protected Variations:** IStudyRepository, IClassroomSyncAdapter, IOSLauncherService, ITokenEncryptionService, IDatabaseConfigService\n",
                    StandardCharsets.UTF_8);

            Path sqlFile = dir.resolve("Oracle_SQL_QuickReference.txt");
            if (!Files.exists(sqlFile)) {
                Files.writeString(sqlFile,
                        "CS-2005 Oracle SQL Quick Reference\n"
                                + "==================================\n"
                                + "1. Connectivity Ping: SELECT 1 FROM DUAL;\n"
                                + "2. Aggregations: SELECT COUNT(*), SUM(DURATION_MINUTES) FROM STUDY_SESSIONS;\n"
                                + "3. Always use parameterized PreparedStatement (?) to prevent SQL injection.\n",
                        StandardCharsets.UTF_8);
            }
            Path osFile = dir.resolve("OS_Concurrency_CheatSheet.md");
            if (!Files.exists(osFile)) {
                Files.writeString(osFile,
                        "# CS-3009 Operating Systems — Process & Thread Notes\n\n"
                                + "- `ProcessBuilder` spawns native child processes asynchronously.\n"
                                + "- `ExecutorService` executes `WorkspaceAction` commands concurrently with isolated error handling.\n",
                        StandardCharsets.UTF_8);
            }
            Path csvSample = dir.resolve("SDA_Bulk_Weeks7to10.csv");
            if (!Files.exists(csvSample)) {
                Files.writeString(csvSample,
                        "Week,Title,Description\n"
                                + "7,Architectural Layers & Package Dependency Rules,Enforcing strict UI -> BL -> DB unidirectional dependencies.\n"
                                + "8,Database Mapping & Pure Fabrication Repositories,Translating OOP inheritance hierarchies to relational tables.\n"
                                + "9,External System Indirection & Fault Tolerance,Exponential backoff on HTTP 429 and OS process isolation.\n"
                                + "10,Final Design Walkthrough & Viva Defense,End-to-end traceability from Use Cases to Java 21 implementation.\n",
                        StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
        }
        return dir;
    }
}
