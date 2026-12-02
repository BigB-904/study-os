package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SyllabusTopic;
import com.studyos.bl.model.TopicStatus;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Accordion;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class OutlineTrackerView extends VBox implements SubjectChangeListener {
    private final AcademicController academicController;

    private final ComboBox<Subject> subjectSelector = new ComboBox<>();
    private final ProgressBar outlineProgressBar = new ProgressBar(0);
    private final Label outlinePctLabel = new Label("0% Covered");

    private final Spinner<Integer> weekSpinner = new Spinner<>(1, 18, 1);
    private final TextField topicTitleField = new TextField();
    private final TextField topicDescField = new TextField();
    private final Label formErrorLabel = new Label();

    private final Accordion weekAccordion = new Accordion();
    private boolean suppressComboReload;

    public OutlineTrackerView(AcademicController academicController) {
        this.academicController = academicController;
        getStyleClass().add("page-container");

        VBox topCard = new VBox(12);
        topCard.getStyleClass().add("card");

        HBox selectorRow = new HBox(12);
        selectorRow.setAlignment(Pos.CENTER_LEFT);
        Label header = new Label("Semester Outline & Weekly Topics");
        header.getStyleClass().add("card-title");

        subjectSelector.setPrefWidth(310);
        subjectSelector.setOnAction(e -> {
            if (!suppressComboReload) {
                renderSelectedSubjectOutline();
            }
        });

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Button bulkImportBtn = new Button("Bulk Import CSV / TXT...");
        bulkImportBtn.getStyleClass().add("btn-secondary");
        bulkImportBtn.setOnAction(e -> handleBulkImportFileSelection());

        selectorRow.getChildren().addAll(header, subjectSelector, sp, bulkImportBtn);

        HBox progressRow = new HBox(12);
        progressRow.setAlignment(Pos.CENTER_LEFT);
        outlineProgressBar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(outlineProgressBar, Priority.ALWAYS);
        outlinePctLabel.getStyleClass().add("mastery-pct-label");
        progressRow.getChildren().addAll(new Label("Course Mastery:"), outlineProgressBar, outlinePctLabel);

        HBox addTopicRow = new HBox(10);
        addTopicRow.setAlignment(Pos.CENTER_LEFT);
        weekSpinner.setPrefWidth(85);
        topicTitleField.setPromptText("Topic Title (e.g., GoF Adapter & Strategy Patterns)");
        topicTitleField.setPrefWidth(270);
        topicDescField.setPromptText("Key learning outcomes / notes...");
        HBox.setHgrow(topicDescField, Priority.ALWAYS);

        Button addTopicBtn = new Button("+ Add Topic");
        addTopicBtn.getStyleClass().add("btn-primary");
        addTopicBtn.setOnAction(e -> {
            Subject current = subjectSelector.getValue();
            if (current == null) {
                showFormError("Select a subject first.");
                return;
            }
            if (topicTitleField.getText() == null || topicTitleField.getText().isBlank()) {
                topicTitleField.getStyleClass().add("input-invalid");
                showFormError("Topic title cannot be blank.");
                return;
            }
            try {
                academicController.addTopicToSubject(current, weekSpinner.getValue(),
                        topicTitleField.getText(), topicDescField.getText());
                topicTitleField.clear();
                topicDescField.clear();
                clearFormError();
            } catch (IllegalArgumentException ex) {
                showFormError(ex.getMessage());
            }
        });

        topicTitleField.textProperty().addListener((obs, o, n) -> clearFormError());
        formErrorLabel.getStyleClass().add("validation-error");
        formErrorLabel.setVisible(false);
        formErrorLabel.setManaged(false);

        addTopicRow.getChildren().addAll(new Label("Week:"), weekSpinner, topicTitleField, topicDescField, addTopicBtn);
        topCard.getChildren().addAll(selectorRow, progressRow, addTopicRow, formErrorLabel);

        VBox outlineCard = new VBox(10);
        outlineCard.getStyleClass().add("card");
        VBox.setVgrow(outlineCard, Priority.ALWAYS);
        Label weekListLabel = new Label("Click any topic row or checkbox to mark it covered");
        weekListLabel.getStyleClass().add("card-subtitle");

        ScrollPane scroll = new ScrollPane(weekAccordion);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        outlineCard.getChildren().addAll(weekListLabel, scroll);

        getChildren().addAll(topCard, outlineCard);
        academicController.addSubjectChangeListener(this);
        reloadSubjects();
    }

    public void selectSubjectById(Integer subjectId) {
        if (subjectId == null) {
            return;
        }
        subjectSelector.getItems().stream()
                .filter(s -> s.getSubjectId() == subjectId)
                .findFirst()
                .ifPresent(subjectSelector::setValue);
    }

    private void reloadSubjects() {
        List<Subject> subjects = academicController.getAllSubjects();
        Subject prev = subjectSelector.getValue();
        suppressComboReload = true;
        subjectSelector.getItems().setAll(subjects);
        if (prev != null) {
            subjects.stream()
                    .filter(s -> s.getSubjectId() == prev.getSubjectId())
                    .findFirst()
                    .ifPresentOrElse(subjectSelector::setValue, () -> {
                        if (!subjects.isEmpty()) {
                            subjectSelector.getSelectionModel().selectFirst();
                        }
                    });
        } else if (!subjects.isEmpty()) {
            subjectSelector.getSelectionModel().selectFirst();
        }
        suppressComboReload = false;
        renderSelectedSubjectOutline();
    }

    private void renderSelectedSubjectOutline() {
        Subject selected = subjectSelector.getValue();
        weekAccordion.getPanes().clear();
        if (selected == null) {
            animateProgress(0.0);
            outlinePctLabel.setText("0% Covered");
            return;
        }

        Subject hydrated = academicController.getSubjectWithTopics(selected.getSubjectId());
        if (hydrated == null) {
            return;
        }

        double pct = hydrated.calculateOutlineProgress();
        animateProgress(pct / 100.0);
        long doneCount = hydrated.getSyllabusTopics().stream()
                .filter(t -> t.getStatus() == TopicStatus.COMPLETED).count();
        outlinePctLabel.setText(String.format("%.1f%% (%d / %d topics completed)",
                pct, doneCount, hydrated.getSyllabusTopics().size()));

        Map<Integer, List<SyllabusTopic>> byWeek = new TreeMap<>();
        for (SyllabusTopic topic : hydrated.getSyllabusTopics()) {
            byWeek.computeIfAbsent(topic.getWeekNumber(), k -> new ArrayList<>()).add(topic);
        }

        TitledPane firstExpanded = null;
        for (Map.Entry<Integer, List<SyllabusTopic>> entry : byWeek.entrySet()) {
            int weekNo = entry.getKey();
            List<SyllabusTopic> weekTopics = entry.getValue();
            long weekDone = weekTopics.stream().filter(t -> t.getStatus() == TopicStatus.COMPLETED).count();

            VBox weekBox = new VBox(8);
            weekBox.setPadding(new Insets(10));
            for (SyllabusTopic topic : weekTopics) {
                HBox row = new HBox(10);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("row-item-interactive");

                CheckBox doneCb = new CheckBox();
                doneCb.setSelected(topic.getStatus() == TopicStatus.COMPLETED);
                doneCb.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
                doneCb.setOnAction(e -> academicController.updateTopicStatus(
                        topic, doneCb.isSelected() ? TopicStatus.COMPLETED : TopicStatus.UNCOVERED));

                VBox textCol = new VBox(2);
                Label tTitle = new Label(topic.getTopicTitle());
                tTitle.getStyleClass().add("section-label-bold");
                textCol.getChildren().add(tTitle);
                if (topic.getDescription() != null && !topic.getDescription().isBlank()) {
                    Label tDesc = new Label(topic.getDescription());
                    tDesc.getStyleClass().add("card-subtitle");
                    tDesc.setWrapText(true);
                    textCol.getChildren().add(tDesc);
                }

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label statusBadge = new Label(topic.getStatus().name());
                statusBadge.getStyleClass().add(topic.getStatus() == TopicStatus.COMPLETED ? "badge-green" : "badge-orange");

                row.getChildren().addAll(doneCb, textCol, spacer, statusBadge);
                row.setOnMouseClicked(e -> {
                    TopicStatus next = topic.getStatus() == TopicStatus.COMPLETED
                            ? TopicStatus.UNCOVERED
                            : TopicStatus.COMPLETED;
                    academicController.updateTopicStatus(topic, next);
                });
                weekBox.getChildren().add(row);
            }

            TitledPane pane = new TitledPane(
                    String.format("Week %02d — %d / %d Completed", weekNo, weekDone, weekTopics.size()),
                    weekBox
            );
            if (firstExpanded == null && weekDone < weekTopics.size()) {
                firstExpanded = pane;
            }
            weekAccordion.getPanes().add(pane);
        }

        if (firstExpanded != null) {
            weekAccordion.setExpandedPane(firstExpanded);
        } else if (!weekAccordion.getPanes().isEmpty()) {
            weekAccordion.setExpandedPane(weekAccordion.getPanes().getFirst());
        }
    }

    private void animateProgress(double targetFraction) {
        Timeline timeline = new Timeline(
                new KeyFrame(Duration.millis(320),
                        new KeyValue(outlineProgressBar.progressProperty(), targetFraction))
        );
        timeline.play();
    }

    private void handleBulkImportFileSelection() {
        Subject selected = subjectSelector.getValue();
        if (selected == null) {
            showFormError("Select a subject before importing a CSV/TXT outline.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Syllabus Outline CSV or TXT File");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Outline Files (*.csv, *.txt)", "*.csv", "*.txt")
        );
        File chosen = chooser.showOpenDialog(getScene() != null ? getScene().getWindow() : null);
        if (chosen == null) {
            return;
        }
        try {
            List<SyllabusTopic> preview = academicController.parseOutlineFilePreview(selected.getSubjectId(), chosen.toPath());
            openBulkPreviewModal(selected, chosen.getName(), preview);
        } catch (IOException | IllegalArgumentException ex) {
            showFormError("Import error: " + ex.getMessage());
        }
    }

    private void openBulkPreviewModal(Subject subject, String fileName, List<SyllabusTopic> previewTopics) {
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            modal.initOwner(getScene().getWindow());
        }
        modal.setTitle("Preview Outline Import — " + subject.getCourseCode());

        VBox root = new VBox(12);
        root.setPadding(new Insets(18));
        root.getStyleClass().add("card");

        Label heading = new Label("Parsed " + previewTopics.size() + " syllabus topic(s) from '" + fileName + "'");
        heading.getStyleClass().add("card-title");

        TableView<SyllabusTopic> previewTable = new TableView<>();
        TableColumn<SyllabusTopic, String> wkCol = new TableColumn<>("Week");
        wkCol.setCellValueFactory(c -> new SimpleStringProperty("Week " + c.getValue().getWeekNumber()));
        wkCol.setPrefWidth(80);

        TableColumn<SyllabusTopic, String> titleCol = new TableColumn<>("Topic Title");
        titleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTopicTitle()));
        titleCol.setPrefWidth(230);

        TableColumn<SyllabusTopic, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDescription()));
        descCol.setPrefWidth(260);

        previewTable.getColumns().addAll(List.of(wkCol, titleCol, descCol));
        previewTable.getItems().setAll(previewTopics);
        VBox.setVgrow(previewTable, Priority.ALWAYS);

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button cancelBtn = new Button("Cancel");
        cancelBtn.getStyleClass().add("btn-secondary");
        cancelBtn.setOnAction(e -> modal.close());

        Button confirmBtn = new Button("Import " + previewTopics.size() + " Topics");
        confirmBtn.getStyleClass().add("btn-primary");
        confirmBtn.setOnAction(e -> {
            academicController.importBulkTopics(previewTopics);
            modal.close();
        });
        footer.getChildren().addAll(cancelBtn, confirmBtn);

        root.getChildren().addAll(heading, previewTable, footer);
        Scene scene = new Scene(root, 620, 420);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }

    private void showFormError(String msg) {
        formErrorLabel.setText(msg);
        formErrorLabel.setVisible(true);
        formErrorLabel.setManaged(true);
    }

    private void clearFormError() {
        topicTitleField.getStyleClass().remove("input-invalid");
        formErrorLabel.setVisible(false);
        formErrorLabel.setManaged(false);
    }

    @Override
    public void onAcademicDataChanged() {
        reloadSubjects();
    }
}
