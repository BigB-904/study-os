package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.TaskPriority;
import com.studyos.bl.model.TaskStatus;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TasksView extends VBox implements SubjectChangeListener {
    private final AcademicController academicController;

    private final TextField descInput = new TextField();
    private final ComboBox<Subject> subjectCombo = new ComboBox<>();
    private final ComboBox<TaskPriority> priorityCombo = new ComboBox<>();
    private final DatePicker dueDatePicker = new DatePicker(LocalDate.now());
    private final Label validationErrorLbl = new Label();
    private final Label pastDateWarningLbl = new Label("Selected due date is in the past — this task will be marked OVERDUE.");

    private final ProgressBar completionBar = new ProgressBar(0);
    private final Label completionSummaryLbl = new Label("0 / 0 Completed");
    private final VBox tasksListContainer = new VBox(8);
    private String activeFilter = "ALL";

    public TasksView(AcademicController academicController) {
        this.academicController = academicController;
        getStyleClass().add("page-container");

        VBox createCard = new VBox(10);
        createCard.getStyleClass().add("card");
        HBox titleRow = new HBox(8);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label cardTitle = new Label("Daily Study Tasks & Action Items");
        cardTitle.getStyleClass().add("card-title");
        Region headSpacer = new Region();
        HBox.setHgrow(headSpacer, Priority.ALWAYS);
        Label clickHint = new Label("Click any task row to edit details or due date");
        clickHint.getStyleClass().add("card-subtitle");
        titleRow.getChildren().addAll(cardTitle, headSpacer, clickHint);

        HBox formRow = new HBox(10);
        formRow.setAlignment(Pos.CENTER_LEFT);
        descInput.setPromptText("Enter study task description...");
        HBox.setHgrow(descInput, Priority.ALWAYS);

        subjectCombo.setPrefWidth(200);
        priorityCombo.getItems().setAll(TaskPriority.values());
        priorityCombo.setValue(TaskPriority.MEDIUM);
        priorityCombo.setPrefWidth(120);
        dueDatePicker.setPrefWidth(145);

        Button createBtn = new Button("+ Add Task");
        createBtn.getStyleClass().add("btn-primary");

        Runnable handleCreate = () -> {
            String desc = descInput.getText();
            if (desc == null || desc.isBlank()) {
                descInput.getStyleClass().add("input-invalid");
                validationErrorLbl.setText("Task title/description cannot be blank.");
                validationErrorLbl.setVisible(true);
                validationErrorLbl.setManaged(true);
                return;
            }
            Subject sel = subjectCombo.getValue();
            Integer subjectId = (sel != null && sel.getSubjectId() > 0) ? sel.getSubjectId() : null;
            academicController.createTask(subjectId, desc, priorityCombo.getValue(), dueDatePicker.getValue());
            descInput.clear();
            descInput.getStyleClass().remove("input-invalid");
            validationErrorLbl.setVisible(false);
            validationErrorLbl.setManaged(false);
        };

        createBtn.setOnAction(e -> handleCreate.run());
        descInput.setOnAction(e -> handleCreate.run());
        descInput.textProperty().addListener((obs, o, n) -> {
            descInput.getStyleClass().remove("input-invalid");
            validationErrorLbl.setVisible(false);
            validationErrorLbl.setManaged(false);
        });

        validationErrorLbl.getStyleClass().add("validation-error");
        validationErrorLbl.setVisible(false);
        validationErrorLbl.setManaged(false);

        pastDateWarningLbl.getStyleClass().add("badge-orange");
        pastDateWarningLbl.setVisible(false);
        pastDateWarningLbl.setManaged(false);
        dueDatePicker.valueProperty().addListener((obs, oldDate, newDate) -> {
            boolean isPast = newDate != null && newDate.isBefore(LocalDate.now());
            pastDateWarningLbl.setVisible(isPast);
            pastDateWarningLbl.setManaged(isPast);
        });

        formRow.getChildren().addAll(descInput, subjectCombo, priorityCombo, dueDatePicker, createBtn);
        createCard.getChildren().addAll(titleRow, formRow, pastDateWarningLbl, validationErrorLbl);

        VBox listCard = new VBox(12);
        listCard.getStyleClass().add("card");
        VBox.setVgrow(listCard, Priority.ALWAYS);

        HBox filterAndProgress = new HBox(10);
        filterAndProgress.setAlignment(Pos.CENTER_LEFT);
        Button allBtn = filterButton("All", "ALL");
        Button pendingBtn = filterButton("Pending", "PENDING");
        Button overdueBtn = filterButton("Overdue", "OVERDUE");
        Button doneBtn = filterButton("Completed", "COMPLETED");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        completionSummaryLbl.getStyleClass().add("card-subtitle");
        completionBar.setPrefWidth(200);
        filterAndProgress.getChildren().addAll(allBtn, pendingBtn, overdueBtn, doneBtn, spacer, completionSummaryLbl, completionBar);

        ScrollPane scroll = new ScrollPane(tasksListContainer);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        listCard.getChildren().addAll(filterAndProgress, scroll);
        getChildren().addAll(createCard, listCard);

        academicController.addSubjectChangeListener(this);
        refreshTasks();
    }

    private Button filterButton(String text, String code) {
        Button b = new Button(text);
        b.getStyleClass().add("btn-secondary");
        b.setOnAction(e -> {
            activeFilter = code;
            refreshTasks();
        });
        return b;
    }

    public void refreshTasks() {
        List<Subject> subjects = academicController.getAllSubjects();
        Map<Integer, Subject> subMap = new HashMap<>();
        for (Subject s : subjects) {
            subMap.put(s.getSubjectId(), s);
        }

        Subject prev = subjectCombo.getValue();
        subjectCombo.getItems().clear();
        subjectCombo.getItems().add(new Subject(0, "GEN", "General (No Subject)", 0, "#6B5B4B", null));
        subjectCombo.getItems().addAll(subjects);
        if (prev != null) {
            subjectCombo.setValue(prev);
        } else {
            subjectCombo.getSelectionModel().selectFirst();
        }

        List<StudyTask> allTasks = academicController.getAllTasks();
        long completedCount = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long overdueCount = allTasks.stream().filter(StudyTask::isOverdue).count();
        double progressPct = academicController.recalculateDailyProgress();
        completionBar.setProgress(progressPct / 100.0);
        completionSummaryLbl.setText(String.format("%d / %d Completed (%.0f%%)%s",
                completedCount, allTasks.size(), progressPct,
                overdueCount > 0 ? " • " + overdueCount + " Overdue" : ""));

        tasksListContainer.getChildren().clear();
        for (StudyTask task : allTasks) {
            boolean show = switch (activeFilter) {
                case "PENDING" -> task.getStatus() == TaskStatus.PENDING && !task.isOverdue();
                case "OVERDUE" -> task.isOverdue();
                case "COMPLETED" -> task.getStatus() == TaskStatus.COMPLETED;
                default -> true;
            };
            if (!show) {
                continue;
            }

            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("row-item-interactive");

            CheckBox checkBox = new CheckBox();
            checkBox.setSelected(task.getStatus() == TaskStatus.COMPLETED);
            checkBox.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            checkBox.setOnAction(e -> academicController.toggleTaskStatus(task, checkBox.isSelected()));

            Text desc = new Text(task.getDescription());
            desc.getStyleClass().add(task.getStatus() == TaskStatus.COMPLETED ? "task-completed-text" : "task-normal-text");

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            row.getChildren().addAll(checkBox, desc, sp);

            if (task.getSubjectId() != null && subMap.containsKey(task.getSubjectId())) {
                Subject sub = subMap.get(task.getSubjectId());
                Label subLbl = new Label(sub.getCourseCode());
                subLbl.getStyleClass().add("subject-pill");
                subLbl.setStyle("-fx-background-color: " + sub.getColorBadge() + ";");
                row.getChildren().add(subLbl);
            }

            Label prioBadge = new Label(task.getPriority().name());
            prioBadge.getStyleClass().add(switch (task.getPriority()) {
                case HIGH -> "badge-red";
                case MEDIUM -> "badge-orange";
                case LOW -> "badge-blue";
            });
            row.getChildren().add(prioBadge);

            if (task.getDueDate() != null) {
                Label dueLbl = new Label("Due: " + task.getDueDate());
                dueLbl.getStyleClass().add("card-subtitle");
                row.getChildren().add(dueLbl);
            }

            if (task.isOverdue()) {
                Label overdueLbl = new Label("OVERDUE");
                overdueLbl.getStyleClass().add("badge-red");
                row.getChildren().add(overdueLbl);
            }

            Button editBtn = new Button("Edit");
            editBtn.getStyleClass().add("btn-secondary");
            editBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            editBtn.setOnAction(e -> TaskEditModal.show(
                    getScene() != null ? getScene().getWindow() : null,
                    academicController,
                    task
            ));

            Button deleteBtn = new Button("Delete");
            deleteBtn.getStyleClass().add("btn-danger");
            deleteBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            deleteBtn.setOnAction(e -> academicController.deleteTask(task.getTaskId()));
            row.getChildren().addAll(editBtn, deleteBtn);

            row.setOnMouseClicked(e -> TaskEditModal.show(
                    getScene() != null ? getScene().getWindow() : null,
                    academicController,
                    task
            ));

            tasksListContainer.getChildren().add(row);
        }

        if (tasksListContainer.getChildren().isEmpty()) {
            Label empty = new Label("No study tasks match the selected filter.");
            empty.getStyleClass().add("card-subtitle");
            tasksListContainer.getChildren().add(empty);
        }
    }

    @Override
    public void onAcademicDataChanged() {
        refreshTasks();
    }
}
