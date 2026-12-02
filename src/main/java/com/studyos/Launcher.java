package com.studyos;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.ClassroomSyncController;
import com.studyos.bl.controller.ControllerRegistry;
import com.studyos.bl.controller.StudyEventBus;
import com.studyos.bl.controller.SystemConfigController;
import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.interfaces.IClassroomSyncAdapter;
import com.studyos.bl.interfaces.IDatabaseConfigService;
import com.studyos.bl.interfaces.IOSLauncherService;
import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.interfaces.ITokenEncryptionService;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.DatabaseConnectionStatus;
import com.studyos.bl.model.SessionSummaryDTO;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SyncSimulationMode;
import com.studyos.bl.model.SyncSummaryDTO;
import com.studyos.db.OracleDBConnectionManager;
import com.studyos.db.OracleDatabaseConfigService;
import com.studyos.db.OracleStudyRepository;
import com.studyos.db.SchemaInitializer;
import com.studyos.service.GoogleClassroomAdapter;
import com.studyos.service.NativeOSLauncher;
import com.studyos.service.TokenEncryptionService;
import com.studyos.ui.StudyOSApp;
import javafx.application.Application;

import java.util.Arrays;
import java.util.List;

public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        bootstrapApplication();
        if (args != null && Arrays.asList(args).contains("--verify-headless")) {
            runHeadlessVerificationSuite();
            ControllerRegistry.runShutdownHook();
            return;
        }
        Application.launch(StudyOSApp.class, args);
    }

    public static void bootstrapApplication() {
        OracleDBConnectionManager connectionManager = OracleDBConnectionManager.getInstance();
        IStudyRepository repository = new OracleStudyRepository(connectionManager);
        SchemaInitializer schemaInitializer = new SchemaInitializer(connectionManager);
        schemaInitializer.initializeAndSeed(repository);

        IDatabaseConfigService databaseConfigService = new OracleDatabaseConfigService(connectionManager, schemaInitializer);
        ITokenEncryptionService encryptionService = new TokenEncryptionService();
        IOSLauncherService osLauncher = new NativeOSLauncher();
        IClassroomSyncAdapter classroomAdapter = new GoogleClassroomAdapter();
        StudyEventBus eventBus = new StudyEventBus();

        AcademicController academicController = new AcademicController(repository, osLauncher, eventBus);
        WorkspaceController workspaceController = new WorkspaceController(repository, osLauncher, eventBus);
        academicController.setTaskCompletedHook(workspaceController::incrementSessionCompletedTasks);

        SystemConfigController systemConfigController = new SystemConfigController(
                databaseConfigService,
                encryptionService,
                repository,
                eventBus
        );
        ClassroomSyncController classroomSyncController = new ClassroomSyncController(
                repository,
                classroomAdapter,
                encryptionService,
                eventBus
        );

        ControllerRegistry.initialize(
                academicController,
                workspaceController,
                classroomSyncController,
                systemConfigController,
                eventBus,
                connectionManager::shutdown
        );
    }

    private static void runHeadlessVerificationSuite() {
        AcademicController academic = ControllerRegistry.getAcademicController();
        WorkspaceController workspace = ControllerRegistry.getWorkspaceController();
        SystemConfigController config = ControllerRegistry.getSystemConfigController();
        ClassroomSyncController sync = ControllerRegistry.getClassroomSyncController();

        DatabaseConnectionStatus dbStatus = config.testConnection(DatabaseConfig.defaultEmbedded(), "");
        if (!dbStatus.isConnected() || !dbStatus.isDualQueryPassed() || dbStatus.getDetectedTables() != 10) {
            throw new IllegalStateException("Database verification failed: " + dbStatus.getSummaryMessage());
        }

        List<Subject> subjects = academic.getAllSubjects();
        List<AcademicPerson> contacts = academic.getAllAcademicContacts();
        double dailyPct = academic.recalculateDailyProgress();
        if (subjects.size() < 4 || contacts.size() < 7 || academic.getSubjectCache().size() != subjects.size()) {
            throw new IllegalStateException("Seed verification failed: subjects=" + subjects.size()
                    + ", contacts=" + contacts.size());
        }

        try {
            sync.authorizeGoogleAccount("sim_code:student@nu.edu.pk");
        } catch (Exception ex) {
            throw new IllegalStateException("OAuth verification failed", ex);
        }

        sync.setSyncSimulationMode(SyncSimulationMode.HTTP_429_RATE_LIMIT);
        SyncSummaryDTO syncSummary = sync.synchronizeClassroom(null);
        sync.setSyncSimulationMode(SyncSimulationMode.NORMAL);
        if (!syncSummary.isSuccess() || syncSummary.getTotalFetched() == 0) {
            throw new IllegalStateException("Classroom sync verification failed: " + syncSummary.getStatusMessage());
        }

        workspace.startManualFocusSession();
        SessionSummaryDTO summary = workspace.endActiveSessionAndSave("Automated headless verification session.");
        if (summary.getTotalSessionsCount() < 1) {
            throw new IllegalStateException("Session SQL aggregation verification failed.");
        }

        System.out.println("=== STUDY OS HEADLESS VERIFICATION PASSED ===");
        System.out.println("DB Status        : " + dbStatus.getSummaryMessage());
        System.out.println("Seeded Subjects  : " + subjects.size());
        System.out.println("Academic Contacts: " + contacts.size() + " polymorphic records");
        System.out.println("Daily Progress   : " + String.format("%.1f%%", dailyPct));
        System.out.println("GCR Sync Result  : " + syncSummary.getStatusMessage());
        System.out.println("SQL Sessions     : " + summary.getTotalSessionsCount()
                + " total (" + summary.getTotalFocusMinutes() + " cumulative min)");
    }
}
