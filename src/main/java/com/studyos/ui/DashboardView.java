package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.TaskPriority;
import com.studyos.bl.model.TaskStatus;
import com.studyos.bl.model.UrgencyLevel;
import com.studyos.bl.model.WorkspaceProfile;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DashboardView extends ScrollPane implements SubjectChangeListener {
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("MMM dd, HH:mm");

    private final AcademicController academicController;
    private final WorkspaceController workspaceController;
    private final NavigationRouter router;
    private final Runnable onTimerStateChanged;

    private final Label kpiSubjects = new Label("0");
    private final Label kpiTasksDone = new Label("0 / 0");
    private final Label kpiUpcomingExams = new Label("0");
    private final Label kpiGcrDue = new Label("0");

    private final ComboBox<Subject> quickSubjectCombo = new ComboBox<>();
    private final TextField quickTaskInput = new TextField();
    private final ComboBox<TaskPriority> quickPriorityCombo = new ComboBox<>();
    private final Label quickTaskError = new Label();

    private final ProgressBar dailyTaskProgress = new ProgressBar(0);
    private final Label dailyTaskRatioLbl = new Label("0% completed");
    private final VBox quickTaskList = new VBox(8);
    private final FlowPane subjectCardsPane = new FlowPane(14, 14);
    private final VBox examPreviewBox = new VBox(8);
    private final VBox workspaceQuickBox = new VBox(8);

    public DashboardView(AcademicController academicController,
                         WorkspaceController workspaceController,
                         NavigationRouter router,
                         Runnable onTimerStateChanged) {
        this.academicController = academicController;
        this.workspaceController = workspaceController;
        this.router = router;
        this.onTimerStateChanged = onTimerStateChanged;

        setFitToWidth(true);
        VBox container = new VBox(18);
        container.getStyleClass().add("page-container");

        GridPane kpiRow = new GridPane();
        kpiRow.setHgap(14);
        kpiRow.add(buildStatCard("Enrolled Subjects", kpiSubjects, "#7C4D33", () -> router.goToSubjects()), 0, 0);
        kpiRow.add(buildStatCard("Study Tasks Completed", kpiTasksDone, "#4A6B4E", () -> router.goToTasks()), 1, 0);
        kpiRow.add(buildStatCard("Upcoming Exams", kpiUpcomingExams, "#9A5B25", () -> router.goToExams(null)), 2, 0);
        kpiRow.add(buildStatCard("Classroom Deadlines", kpiGcrDue, "#5B4B73", () -> router.goToCalendar(LocalDate.now())), 3, 0);

        VBox quickTaskCard = buildQuickTaskCard();

        HBox lowerColumns = new HBox(16);
        VBox leftCol = new VBox(16);
        HBox.setHgrow(leftCol, Priority.ALWAYS);

        VBox subjectsSection = new VBox(10);
        subjectsSection.getStyleClass().add("card");
        HBox subTitleRow = new HBox(8);
        subTitleRow.setAlignment(Pos.CENTER_LEFT);
        Label subHeader = new Label("Semester Subjects & Outline Mastery");
        subHeader.getStyleClass().add("card-title");
        Label subHint = new Label("Click any course card for details & quick actions");
        subHint.getStyleClass().add("card-subtitle");
        Region subSpacer = new Region();
        HBox.setHgrow(subSpacer, Priority.ALWAYS);
        subTitleRow.getChildren().addAll(subHeader, subSpacer, subHint);
        subjectsSection.getChildren().addAll(subTitleRow, subjectCardsPane);
        leftCol.getChildren().add(subjectsSection);

        VBox rightCol = new VBox(16);
        rightCol.setPrefWidth(390);

        VBox examsCard = new VBox(10);
        examsCard.getStyleClass().add("card");
        Label exHeader = new Label("Upcoming Exam Radar");
        exHeader.getStyleClass().add("card-title");
        examsCard.getChildren().addAll(exHeader, examPreviewBox);

        VBox wsCard = new VBox(10);
        wsCard.getStyleClass().add("card");
        Label wsHeader = new Label("One-Click Study Workspaces");
        wsHeader.getStyleClass().add("card-title");
        wsCard.getChildren().addAll(wsHeader, workspaceQuickBox);

        rightCol.getChildren().addAll(examsCard, wsCard);
        lowerColumns.getChildren().addAll(leftCol, rightCol);

        container.getChildren().addAll(kpiRow, quickTaskCard, lowerColumns);
        setContent(container);

        academicController.addSubjectChangeListener(this);
        refreshView();
    }

    private VBox buildStatCard(String title, Label valueLabel, String accentHex, Runnable onClick) {
        VBox card = new VBox(6);
        card.getStyleClass().add("card-interactive");
        card.setPrefWidth(285);
        card.setStyle("-fx-border-width: 1 1 1 5; -fx-border-color: #DFD3C3 #DFD3C3 #DFD3C3 " + accentHex + ";");
        valueLabel.getStyleClass().add("stat-value");
        Label caption = new Label(title);
        caption.getStyleClass().add("stat-label");
        card.getChildren().addAll(valueLabel, caption);
        card.setOnMouseClicked(e -> {
            if (onClick != null) {
                onClick.run();
            }
        });
        return card;
    }

    private VBox buildQuickTaskCard() {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");

        HBox headerRow = new HBox(12);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Quick Daily Tasks");
        title.getStyleClass().add("card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        dailyTaskRatioLbl.getStyleClass().add("card-subtitle");
        dailyTaskProgress.setPrefWidth(180);
        headerRow.getChildren().addAll(title, spacer, dailyTaskRatioLbl, dailyTaskProgress);

        HBox formRow = new HBox(10);
        formRow.setAlignment(Pos.CENTER_LEFT);
        quickTaskInput.setPromptText("What do you need to accomplish today? (Press Enter or Add Task)");
        HBox.setHgrow(quickTaskInput, Priority.ALWAYS);

        quickSubjectCombo.setPromptText("Link Subject (Optional)");
        quickSubjectCombo.setPrefWidth(210);

        quickPriorityCombo.getItems().setAll(TaskPriority.values());
        quickPriorityCombo.setValue(TaskPriority.MEDIUM);
        quickPriorityCombo.setPrefWidth(120);

        Button addBtn = new Button("+ Add Task");
        addBtn.getStyleClass().add("btn-primary");

        Runnable submitTask = () -> {
            String text = quickTaskInput.getText();
            if (text == null || text.isBlank()) {
                quickTaskInput.getStyleClass().add("input-invalid");
                quickTaskError.setText("Task title cannot be blank.");
                quickTaskError.setVisible(true);
                quickTaskError.setManaged(true);
                return;
            }
            Subject sel = quickSubjectCombo.getValue();
            Integer subId = (sel != null && sel.getSubjectId() > 0) ? sel.getSubjectId() : null;
            academicController.createTask(subId, text, quickPriorityCombo.getValue(), LocalDate.now());
            quickTaskInput.clear();
            quickTaskInput.getStyleClass().remove("input-invalid");
            quickTaskError.setVisible(false);
            quickTaskError.setManaged(false);
        };

        addBtn.setOnAction(e -> submitTask.run());
        quickTaskInput.setOnAction(e -> submitTask.run());
        quickTaskInput.textProperty().addListener((obs, o, n) -> {
            quickTaskInput.getStyleClass().remove("input-invalid");
            quickTaskError.setVisible(false);
            quickTaskError.setManaged(false);
        });

        quickTaskError.getStyleClass().add("validation-error");
        quickTaskError.setVisible(false);
        quickTaskError.setManaged(false);

        formRow.getChildren().addAll(quickTaskInput, quickSubjectCombo, quickPriorityCombo, addBtn);
        card.getChildren().addAll(headerRow, formRow, quickTaskError, quickTaskList);
        return card;
    }

    public void refreshView() {
        List<Subject> subjects = academicController.getAllSubjects();
        List<StudyTask> tasks = academicController.getAllTasks();
        List<ExamSchedule> exams = academicController.getAllExams();
        List<ClassroomAssignment> gcr = academicController.getAllClassroomAssignments();
        List<WorkspaceProfile> workspaces = workspaceController.getAllWorkspaces();

        Map<Integer, Subject> subjectMap = new HashMap<>();
        for (Subject s : subjects) {
            subjectMap.put(s.getSubjectId(), s);
        }

        Subject previousSel = quickSubjectCombo.getValue();
        quickSubjectCombo.getItems().clear();
        quickSubjectCombo.getItems().add(new Subject(0, "GEN", "General Task", 0, "#6B5B4B", null));
        quickSubjectCombo.getItems().addAll(subjects);
        if (previousSel != null) {
            quickSubjectCombo.setValue(previousSel);
        } else {
            quickSubjectCombo.getSelectionModel().selectFirst();
        }

        long completedTasks = tasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long activeExams = exams.stream().filter(e -> !e.isCompleted()).count();

        kpiSubjects.setText(String.valueOf(subjects.size()));
        kpiTasksDone.setText(completedTasks + " / " + tasks.size());
        kpiUpcomingExams.setText(String.valueOf(activeExams));
        kpiGcrDue.setText(String.valueOf(gcr.size()));

        double progressPct = academicController.recalculateDailyProgress();
        dailyTaskProgress.setProgress(progressPct / 100.0);
        dailyTaskRatioLbl.setText(String.format("%.0f%% completed", progressPct));

        quickTaskList.getChildren().clear();
        tasks.stream().limit(5).forEach(task -> {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("row-item-interactive");

            CheckBox cb = new CheckBox();
            cb.setSelected(task.getStatus() == TaskStatus.COMPLETED);
            cb.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            cb.setOnAction(e -> academicController.toggleTaskStatus(task, cb.isSelected()));

            Text descText = new Text(task.getDescription());
            descText.getStyleClass().add(task.getStatus() == TaskStatus.COMPLETED ? "task-completed-text" : "task-normal-text");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            row.getChildren().addAll(cb, descText, spacer);
            if (task.getSubjectId() != null && subjectMap.containsKey(task.getSubjectId())) {
                Subject s = subjectMap.get(task.getSubjectId());
                Label subTag = new Label(s.getCourseCode());
                subTag.getStyleClass().add("subject-pill");
                subTag.setStyle("-fx-background-color: " + s.getColorBadge() + ";");
                row.getChildren().add(subTag);
            }
            if (task.isOverdue()) {
                Label overdueBadge = new Label("OVERDUE");
                overdueBadge.getStyleClass().add("badge-red");
                row.getChildren().add(overdueBadge);
            }
            row.setOnMouseClicked(e -> TaskEditModal.show(
                    getScene() != null ? getScene().getWindow() : null,
                    academicController,
                    task
            ));
            quickTaskList.getChildren().add(row);
        });

        subjectCardsPane.getChildren().clear();
        for (Subject s : subjects) {
            VBox subCard = new VBox(8);
            subCard.setPrefWidth(260);
            subCard.getStyleClass().add("subcard-interactive");
            subCard.setStyle("-fx-border-width: 1 1 1 5; -fx-border-color: #DFD3C3 #DFD3C3 #DFD3C3 " + s.getColorBadge() + ";");

            Label code = new Label(s.getCourseCode() + " • " + s.getCreditHours() + " Cr");
            code.setStyle("-fx-font-weight: bold; -fx-text-fill: " + s.getColorBadge() + ";");
            Label name = new Label(s.getTitle());
            name.getStyleClass().add("item-heading");
            name.setWrapText(true);

            ProgressBar pb = new ProgressBar(s.calculateOutlineProgressFraction());
            pb.setPrefWidth(230);
            Label pct = new Label(String.format("Outline: %.0f%% (%d topics)",
                    s.calculateOutlineProgress(), s.getSyllabusTopics().size()));
            pct.getStyleClass().add("card-subtitle");

            subCard.getChildren().addAll(code, name, pb, pct);
            subCard.setOnMouseClicked(e -> SubjectDetailModal.show(
                    getScene() != null ? getScene().getWindow() : null,
                    s,
                    academicController,
                    workspaceController,
                    router,
                    onTimerStateChanged
            ));
            subjectCardsPane.getChildren().add(subCard);
        }

        examPreviewBox.getChildren().clear();
        exams.stream().filter(e -> !e.isCompleted()).limit(4).forEach(exam -> {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("row-item-interactive");

            Subject sub = subjectMap.get(exam.getSubjectId());
            String code = sub != null ? sub.getCourseCode() : "COURSE";
            VBox info = new VBox(2);
            Label head = new Label(code + " — " + exam.getExamType());
            head.getStyleClass().add("section-label-bold");
            Label subLine = new Label(exam.getExamDateTime().format(DATE_TIME_FMT) + " • " + exam.formatRemainingCountdown());
            subLine.getStyleClass().add("card-subtitle");
            info.getChildren().addAll(head, subLine);

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            UrgencyLevel level = exam.determineUrgencyLevel();
            Label badge = new Label(level.name());
            badge.getStyleClass().add(switch (level) {
                case GREEN -> "badge-green";
                case ORANGE -> "badge-orange";
                case RED, TODAY -> "badge-red";
            });

            row.getChildren().addAll(info, sp, badge);
            row.setOnMouseClicked(e -> router.goToExams(exam.getExamId()));
            examPreviewBox.getChildren().add(row);
        });
        if (examPreviewBox.getChildren().isEmpty()) {
            Label empty = new Label("No upcoming uncompleted exams.");
            empty.getStyleClass().add("card-subtitle");
            examPreviewBox.getChildren().add(empty);
        }

        workspaceQuickBox.getChildren().clear();
        for (WorkspaceProfile ws : workspaces) {
            HBox wsRow = new HBox(10);
            wsRow.setAlignment(Pos.CENTER_LEFT);
            wsRow.getStyleClass().add("row-item-interactive");

            VBox meta = new VBox(2);
            Label wsName = new Label(ws.getWorkspaceName());
            wsName.getStyleClass().add("section-label-bold");
            Label wsCount = new Label(ws.getActions().size() + " launch item(s)");
            wsCount.getStyleClass().add("card-subtitle");
            meta.getChildren().addAll(wsName, wsCount);

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            Button launchBtn = new Button("Launch");
            launchBtn.getStyleClass().add("btn-success");
            launchBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            launchBtn.setOnAction(e -> {
                List<String> warnings = workspaceController.launchWorkspace(ws);
                if (onTimerStateChanged != null) {
                    onTimerStateChanged.run();
                }
                if (!warnings.isEmpty()) {
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Workspace Launched with Warnings");
                    alert.setHeaderText("Some actions reported OS errors while remaining actions launched:");
                    alert.setContentText(String.join("\n", warnings));
                    alert.showAndWait();
                }
            });

            wsRow.getChildren().addAll(meta, sp, launchBtn);
            wsRow.setOnMouseClicked(e -> router.goToWorkspaces(ws.getSubjectId()));
            workspaceQuickBox.getChildren().add(wsRow);
        }
    }

    @Override
    public void onAcademicDataChanged() {
        refreshView();
    }
}
