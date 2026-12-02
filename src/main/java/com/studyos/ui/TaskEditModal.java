package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.TaskPriority;
import com.studyos.bl.model.TaskStatus;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;

public final class TaskEditModal {

    private TaskEditModal() {
    }

    public static void show(Window owner, AcademicController academicController, StudyTask task) {
        if (task == null) {
            return;
        }
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }
        modal.setTitle("Edit Study Task");

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Label heading = new Label("Edit Study Task");
        heading.getStyleClass().add("modal-title");

        TextField descField = new TextField(task.getDescription());
        descField.setPromptText("Task description...");

        ComboBox<Subject> subjectCombo = new ComboBox<>();
        subjectCombo.setMaxWidth(Double.MAX_VALUE);
        Subject generalOption = new Subject(0, "GEN", "General Task (No Subject)", 0, "#6B5B4B", null);
        subjectCombo.getItems().add(generalOption);
        List<Subject> subjects = academicController.getAllSubjects();
        subjectCombo.getItems().addAll(subjects);
        if (task.getSubjectId() != null && task.getSubjectId() > 0) {
            subjects.stream()
                    .filter(s -> s.getSubjectId() == task.getSubjectId())
                    .findFirst()
                    .ifPresentOrElse(subjectCombo::setValue, () -> subjectCombo.setValue(generalOption));
        } else {
            subjectCombo.setValue(generalOption);
        }

        ComboBox<TaskPriority> priorityCombo = new ComboBox<>();
        priorityCombo.getItems().setAll(TaskPriority.values());
        priorityCombo.setValue(task.getPriority() != null ? task.getPriority() : TaskPriority.MEDIUM);
        priorityCombo.setMaxWidth(Double.MAX_VALUE);

        DatePicker duePicker = new DatePicker(task.getDueDate());
        duePicker.setMaxWidth(Double.MAX_VALUE);

        ComboBox<TaskStatus> statusCombo = new ComboBox<>();
        statusCombo.getItems().setAll(TaskStatus.PENDING, TaskStatus.COMPLETED);
        statusCombo.setValue(task.getStatus() == TaskStatus.COMPLETED ? TaskStatus.COMPLETED : TaskStatus.PENDING);
        statusCombo.setMaxWidth(Double.MAX_VALUE);

        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("validation-error");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        descField.textProperty().addListener((obs, o, n) -> {
            descField.getStyleClass().remove("input-invalid");
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
        });

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);

        Button deleteBtn = new Button("Delete Task");
        deleteBtn.getStyleClass().add("btn-danger");
        deleteBtn.setOnAction(e -> {
            academicController.deleteTask(task.getTaskId());
            modal.close();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button cancelBtn = new Button("Cancel");
        cancelBtn.getStyleClass().add("btn-secondary");
        cancelBtn.setOnAction(e -> modal.close());

        Button saveBtn = new Button("Save Changes");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setOnAction(e -> {
            String desc = descField.getText();
            if (desc == null || desc.isBlank()) {
                descField.getStyleClass().add("input-invalid");
                errorLabel.setText("Task description cannot be blank.");
                errorLabel.setVisible(true);
                errorLabel.setManaged(true);
                return;
            }
            Subject selectedSub = subjectCombo.getValue();
            task.setDescription(desc.trim());
            task.setSubjectId((selectedSub != null && selectedSub.getSubjectId() > 0) ? selectedSub.getSubjectId() : null);
            task.setPriority(priorityCombo.getValue());
            task.setDueDate(duePicker.getValue());
            task.setStatus(statusCombo.getValue());
            try {
                academicController.updateTask(task);
                modal.close();
            } catch (IllegalArgumentException ex) {
                errorLabel.setText(ex.getMessage());
                errorLabel.setVisible(true);
                errorLabel.setManaged(true);
            }
        });

        footer.getChildren().addAll(deleteBtn, spacer, cancelBtn, saveBtn);

        root.getChildren().addAll(
                heading,
                boldLabel("Description:"), descField,
                boldLabel("Subject:"), subjectCombo,
                boldLabel("Priority:"), priorityCombo,
                boldLabel("Due Date:"), duePicker,
                boldLabel("Completion Status:"), statusCombo,
                errorLabel,
                footer
        );

        Scene scene = new Scene(root, 440, 470);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }

    private static Label boldLabel(String text) {
        Label lbl = new Label(text);
        lbl.getStyleClass().add("section-label-bold");
        return lbl;
    }
}
