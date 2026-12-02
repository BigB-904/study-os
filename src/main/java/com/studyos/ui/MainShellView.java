package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.ClassroomSyncController;
import com.studyos.bl.controller.StudyEventBus;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.controller.SystemConfigController;
import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.model.GoogleAuthToken;
import com.studyos.bl.model.Student;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SyncSummaryDTO;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MainShellView extends BorderPane implements SubjectChangeListener, NavigationRouter {
    private final AcademicController academicController;
    private final WorkspaceController workspaceController;
    private final ClassroomSyncController classroomSyncController;
    private final SystemConfigController systemConfigController;

    private final Student activeStudent = new Student(1, "FAST-NUCES Student", "student@nu.edu.pk", "Section H");

    private final Label activeSectionTitle = new Label("Command Dashboard");
    private final Label syncLiveStatusLabel = new Label();
    private final ProgressIndicator syncSpinner = new ProgressIndicator();
    private final Label timerBadgeLabel = new Label("Focus Timer: 00:00:00");
    private final Button startOrEndSessionBtn = new Button("View Daily Summary");
    private final Button quickStartTimerBtn = new Button("Start Focus");
    private final Label dbStatusBadge = new Label();
    private final Label studentAccountFooter = new Label();

    private final StackPane contentArea = new StackPane();
    private final List<Button> navButtons = new ArrayList<>();

    private Button dashBtn;
    private Button subjBtn;
    private Button taskBtn;
    private Button outlBtn;
    private Button calBtn;
    private Button examBtn;
    private Button wsBtn;
    private Button resBtn;
    private Button cfgBtn;

    private final DashboardView dashboardView;
    private final SubjectsAndDirectoryView subjectsView;
    private final TasksView tasksView;
    private final OutlineTrackerView outlineView;
    private final WorkspaceManagerView workspaceView;
    private final ExamCountdownView examView;
    private final AcademicCalendarView calendarView;
    private final ResourcePointersView resourcesView;
    private final SettingsView settingsView;

    public MainShellView(AcademicController academicController,
                         WorkspaceController workspaceController,
                         ClassroomSyncController classroomSyncController,
                         SystemConfigController systemConfigController,
                         StudyEventBus eventBus) {
        this.academicController = academicController;
        this.workspaceController = workspaceController;
        this.classroomSyncController = classroomSyncController;
        this.systemConfigController = systemConfigController;

        Runnable timerSyncCallback = this::updateTimerControls;
        this.dashboardView = new DashboardView(academicController, workspaceController, this, timerSyncCallback);
        this.subjectsView = new SubjectsAndDirectoryView(academicController, workspaceController, this, timerSyncCallback);
        this.tasksView = new TasksView(academicController);
        this.outlineView = new OutlineTrackerView(academicController);
        this.workspaceView = new WorkspaceManagerView(academicController, workspaceController, timerSyncCallback);
        this.examView = new ExamCountdownView(academicController);
        this.calendarView = new AcademicCalendarView(academicController);
        this.resourcesView = new ResourcePointersView(academicController);
        this.settingsView = new SettingsView(classroomSyncController, systemConfigController);

        setLeft(buildSidebar());
        setTop(buildTopStatusBar());
        setCenter(contentArea);

        eventBus.register(this);
        eventBus.register(settingsView);

        Timeline focusTicker = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateTimerControls()));
        focusTicker.setCycleCount(Animation.INDEFINITE);
        focusTicker.play();

        refreshDatabaseBadge(systemConfigController.getDatabaseStatusBadge(), systemConfigController.isDatabaseHealthy());
        refreshGoogleFooter();
        switchView("Command Dashboard", dashboardView, dashBtn);
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(4);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(244);

        VBox brandBox = new VBox(2);
        brandBox.setPadding(new Insets(0, 8, 12, 8));
        Label brand = new Label("Study OS");
        brand.getStyleClass().add("brand-title");
        Label sub = new Label("Scholarly Study Desk");
        sub.getStyleClass().add("brand-subtitle");
        brandBox.getChildren().addAll(brand, sub);

        Label coreSec = new Label("ACADEMIC PLANNING");
        coreSec.getStyleClass().add("nav-section-label");

        dashBtn = createNavButton("Command Dashboard", dashboardView);
        subjBtn = createNavButton("Subjects & Instructors", subjectsView);
        taskBtn = createNavButton("Daily Study Tasks", tasksView);
        outlBtn = createNavButton("Semester Outlines", outlineView);
        calBtn = createNavButton("Academic Calendar", calendarView);
        examBtn = createNavButton("Exam Countdowns", examView);

        Label execSec = new Label("STUDY DESK & SYSTEM");
        execSec.getStyleClass().add("nav-section-label");

        wsBtn = createNavButton("Study Workspaces", workspaceView);
        resBtn = createNavButton("Study Resources", resourcesView);
        cfgBtn = createNavButton("Settings & Database", settingsView);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        VBox footerBox = new VBox(3);
        footerBox.getStyleClass().add("sidebar-footer");
        Label studentName = new Label(activeStudent.getName());
        studentName.getStyleClass().add("sidebar-student-name");
        studentAccountFooter.getStyleClass().add("sidebar-student-email");
        footerBox.getChildren().addAll(studentName, studentAccountFooter);

        sidebar.getChildren().addAll(
                brandBox,
                coreSec, dashBtn, subjBtn, taskBtn, outlBtn, calBtn, examBtn,
                execSec, wsBtn, resBtn, cfgBtn,
                spacer, footerBox
        );
        return sidebar;
    }

    private Button createNavButton(String title, Node targetView) {
        Button btn = new Button(title);
        btn.getStyleClass().add("nav-btn");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setOnAction(e -> switchView(title, targetView, btn));
        navButtons.add(btn);
        return btn;
    }

    private void switchView(String title, Node view, Button activeBtn) {
        activeSectionTitle.setText(title);
        contentArea.getChildren().setAll(view);
        for (Button b : navButtons) {
            b.getStyleClass().remove("nav-btn-active");
        }
        if (activeBtn != null && !activeBtn.getStyleClass().contains("nav-btn-active")) {
            activeBtn.getStyleClass().add("nav-btn-active");
        }
    }

    @Override
    public void goToSubjects() {
        switchView("Subjects & Instructors", subjectsView, subjBtn);
    }

    @Override
    public void goToTasks() {
        switchView("Daily Study Tasks", tasksView, taskBtn);
    }

    @Override
    public void goToOutlines(Integer subjectId) {
        if (subjectId != null) {
            outlineView.selectSubjectById(subjectId);
        }
        switchView("Semester Outlines", outlineView, outlBtn);
    }

    @Override
    public void goToResources(Integer subjectId) {
        if (subjectId != null) {
            resourcesView.selectSubjectById(subjectId);
        }
        switchView("Study Resources", resourcesView, resBtn);
    }

    @Override
    public void goToWorkspaces(Integer subjectId) {
        if (subjectId != null) {
            workspaceView.focusSubjectWorkspace(subjectId);
        }
        switchView("Study Workspaces", workspaceView, wsBtn);
    }

    @Override
    public void goToExams(Integer highlightExamId) {
        examView.highlightExamById(highlightExamId);
        switchView("Exam Countdowns", examView, examBtn);
    }

    @Override
    public void goToCalendar(LocalDate focusDate) {
        if (focusDate != null) {
            calendarView.focusOnDate(focusDate);
        }
        switchView("Academic Calendar", calendarView, calBtn);
    }

    @Override
    public void openSubjectEditor(Subject editingSubject) {
        switchView("Subjects & Instructors", subjectsView, subjBtn);
        subjectsView.openSubjectModal(editingSubject);
    }

    private HBox buildTopStatusBar() {
        HBox bar = new HBox(12);
        bar.getStyleClass().add("topbar");
        bar.setAlignment(Pos.CENTER_LEFT);

        activeSectionTitle.getStyleClass().add("topbar-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        syncSpinner.setPrefSize(18, 18);
        syncSpinner.setVisible(false);
        syncSpinner.setManaged(false);
        syncLiveStatusLabel.getStyleClass().add("card-subtitle");

        timerBadgeLabel.getStyleClass().add("timer-pill");

        quickStartTimerBtn.getStyleClass().add("btn-secondary");
        quickStartTimerBtn.setOnAction(e -> {
            workspaceController.startManualFocusSession();
            updateTimerControls();
        });

        Button syncBtn = new Button("Sync Classroom");
        syncBtn.getStyleClass().add("btn-secondary");
        syncBtn.setOnAction(e -> triggerClassroomSync(syncBtn));

        startOrEndSessionBtn.getStyleClass().add("btn-primary");
        startOrEndSessionBtn.setOnAction(e -> {
            boolean endNow = workspaceController.hasActiveSession();
            SessionSummaryDialog.showModal(
                    getScene() != null ? getScene().getWindow() : null,
                    workspaceController,
                    endNow
            );
            updateTimerControls();
        });

        bar.getChildren().addAll(
                activeSectionTitle,
                spacer,
                syncSpinner,
                syncLiveStatusLabel,
                timerBadgeLabel,
                quickStartTimerBtn,
                syncBtn,
                dbStatusBadge,
                startOrEndSessionBtn
        );
        return bar;
    }

    private void triggerClassroomSync(Button syncBtn) {
        if (!classroomSyncController.isGoogleConnected()) {
            var tokenOpt = GoogleOAuthDialog.showConsentModal(
                    getScene() != null ? getScene().getWindow() : null,
                    classroomSyncController
            );
            if (tokenOpt.isEmpty()) {
                return;
            }
        }

        syncBtn.setDisable(true);
        syncSpinner.setVisible(true);
        syncSpinner.setManaged(true);

        Task<SyncSummaryDTO> syncTask = new Task<>() {
            @Override
            protected SyncSummaryDTO call() {
                return classroomSyncController.synchronizeClassroom(this::updateMessage);
            }
        };

        syncLiveStatusLabel.textProperty().bind(syncTask.messageProperty());

        syncTask.setOnSucceeded(ev -> {
            syncLiveStatusLabel.textProperty().unbind();
            syncLiveStatusLabel.setText("");
            syncSpinner.setVisible(false);
            syncSpinner.setManaged(false);
            syncBtn.setDisable(false);
            ClassroomSyncDialog.showSummary(
                    getScene() != null ? getScene().getWindow() : null,
                    syncTask.getValue()
            );
        });

        syncTask.setOnFailed(ev -> {
            syncLiveStatusLabel.textProperty().unbind();
            syncLiveStatusLabel.setText("");
            syncSpinner.setVisible(false);
            syncSpinner.setManaged(false);
            syncBtn.setDisable(false);
            Throwable ex = syncTask.getException();
            SyncSummaryDTO failed = new SyncSummaryDTO(false, 0, 0, 0, 0,
                    ex != null ? ex.getMessage() : "Unexpected Classroom sync failure.", List.of());
            ClassroomSyncDialog.showSummary(
                    getScene() != null ? getScene().getWindow() : null,
                    failed
            );
        });

        Thread worker = new Thread(syncTask, "StudyOS-ClassroomSync-Task");
        worker.setDaemon(true);
        worker.start();
    }

    private void updateTimerControls() {
        if (workspaceController.hasActiveSession()) {
            java.time.Duration elapsed = workspaceController.getActiveSessionElapsed();
            long h = elapsed.toHours();
            long m = elapsed.toMinutesPart();
            long s = elapsed.toSecondsPart();
            timerBadgeLabel.setText(String.format("Focus Active: %02d:%02d:%02d", h, m, s));
            if (!timerBadgeLabel.getStyleClass().contains("timer-pill-active")) {
                timerBadgeLabel.getStyleClass().add("timer-pill-active");
            }
            quickStartTimerBtn.setVisible(false);
            quickStartTimerBtn.setManaged(false);
            startOrEndSessionBtn.setText("End Study Session");
            startOrEndSessionBtn.getStyleClass().setAll("btn-success");
        } else {
            timerBadgeLabel.setText("Focus Timer: 00:00:00");
            timerBadgeLabel.getStyleClass().remove("timer-pill-active");
            quickStartTimerBtn.setVisible(true);
            quickStartTimerBtn.setManaged(true);
            startOrEndSessionBtn.setText("View Daily Summary");
            startOrEndSessionBtn.getStyleClass().setAll("btn-primary");
        }
    }

    private void refreshDatabaseBadge(String badgeText, boolean healthy) {
        dbStatusBadge.setText(badgeText);
        dbStatusBadge.getStyleClass().setAll(healthy ? "db-badge-ok" : "db-badge-err");
    }

    private void refreshGoogleFooter() {
        if (classroomSyncController.isGoogleConnected()) {
            GoogleAuthToken tok = classroomSyncController.getConnectedToken();
            studentAccountFooter.setText("Classroom: " + tok.getAccountEmail());
        } else {
            studentAccountFooter.setText(activeStudent.getAcademicEmail());
        }
    }

    @Override
    public void onAcademicDataChanged() {
        updateTimerControls();
    }

    @Override
    public void onDatabaseStatusChanged(String statusBadge, boolean healthy) {
        refreshDatabaseBadge(statusBadge, healthy);
    }

    @Override
    public void onGoogleAccountStatusChanged(GoogleAuthToken token) {
        refreshGoogleFooter();
    }
}
