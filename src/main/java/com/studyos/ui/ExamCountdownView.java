package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.UrgencyLevel;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ExamCountdownView extends VBox implements SubjectChangeListener {
    private static final DateTimeFormatter EXAM_FMT = DateTimeFormatter.ofPattern("EEE, MMM dd yyyy • HH:mm");

    private final AcademicController academicController;

    private final ComboBox<Subject> subjectCombo = new ComboBox<>();
    private final ComboBox<String> examTypeCombo = new ComboBox<>();
    private final DatePicker examDatePicker = new DatePicker(LocalDate.now().plusDays(7));
    private final Spinner<Integer> hourSpinner = new Spinner<>(0, 23, 9);
    private final Spinner<Integer> minuteSpinner = new Spinner<>(0, 59, 0, 15);
    private final TextField scopeField = new TextField();
    private final Label errorLabel = new Label();

    private final FlowPane countdownCardsFlow = new FlowPane(16, 16);
    private final List<Runnable> liveCardUpdaters = new ArrayList<>();
    private Integer highlightedExamId;

    public ExamCountdownView(AcademicController academicController) {
        this.academicController = academicController;
        getStyleClass().add("page-container");

        VBox scheduleCard = new VBox(10);
        scheduleCard.getStyleClass().add("card");
        Label heading = new Label("Exam Schedule & Live Countdowns");
        heading.getStyleClass().add("card-title");

        HBox row1 = new HBox(10);
        row1.setAlignment(Pos.CENTER_LEFT);
        subjectCombo.setPrefWidth(250);

        examTypeCombo.getItems().addAll("Sessional I", "Sessional II", "Midterm Exam", "Quiz", "Lab Viva", "Final Exam");
        examTypeCombo.setEditable(true);
        examTypeCombo.setValue("Midterm Exam");
        examTypeCombo.setPrefWidth(160);

        examDatePicker.setPrefWidth(145);
        hourSpinner.setPrefWidth(72);
        minuteSpinner.setPrefWidth(72);

        row1.getChildren().addAll(
                new Label("Subject:"), subjectCombo,
                new Label("Type:"), examTypeCombo,
                new Label("Date:"), examDatePicker,
                new Label("Time:"), hourSpinner, new Label(":"), minuteSpinner
        );

        HBox row2 = new HBox(10);
        row2.setAlignment(Pos.CENTER_LEFT);
        scopeField.setPromptText("Syllabus scope (e.g., Weeks 1–8: Domain Models, GRASP & GoF Patterns)");
        HBox.setHgrow(scopeField, Priority.ALWAYS);

        Button scheduleBtn = new Button("+ Schedule Exam");
        scheduleBtn.getStyleClass().add("btn-primary");
        scheduleBtn.setOnAction(e -> handleScheduleExam());
        row2.getChildren().addAll(scopeField, scheduleBtn);

        errorLabel.getStyleClass().add("validation-error");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        examDatePicker.valueProperty().addListener((obs, o, n) -> clearError());

        scheduleCard.getChildren().addAll(heading, row1, row2, errorLabel);

        VBox gridContainer = new VBox(10);
        gridContainer.getStyleClass().add("card");
        VBox.setVgrow(gridContainer, Priority.ALWAYS);
        Label subLbl = new Label("Click any exam card to view full syllabus scope, edit date/time, mark completed, or delete");
        subLbl.getStyleClass().add("card-subtitle");

        ScrollPane scroll = new ScrollPane(countdownCardsFlow);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        gridContainer.getChildren().addAll(subLbl, scroll);

        getChildren().addAll(scheduleCard, gridContainer);

        Timeline liveClock = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            for (Runnable updater : liveCardUpdaters) {
                updater.run();
            }
        }));
        liveClock.setCycleCount(Animation.INDEFINITE);
        liveClock.play();

        academicController.addSubjectChangeListener(this);
        refreshExams();
    }

    public void highlightExamById(Integer examId) {
        this.highlightedExamId = examId;
        refreshExams();
    }

    private void handleScheduleExam() {
        clearError();
        Subject subject = subjectCombo.getValue();
        if (subject == null) {
            showError("Please select an academic subject.");
            return;
        }
        String type = examTypeCombo.getEditor().getText();
        if (type == null || type.isBlank()) {
            type = examTypeCombo.getValue();
        }
        if (type == null || type.isBlank()) {
            showError("Exam type cannot be blank.");
            return;
        }
        LocalDate date = examDatePicker.getValue();
        if (date == null) {
            examDatePicker.getStyleClass().add("input-invalid");
            showError("Please pick a valid exam date.");
            return;
        }
        LocalDateTime dt = LocalDateTime.of(date, LocalTime.of(hourSpinner.getValue(), minuteSpinner.getValue()));
        if (!dt.isAfter(LocalDateTime.now())) {
            examDatePicker.getStyleClass().add("input-invalid");
            showError("Past or current date/time rejected. Exam must be scheduled in the future.");
            return;
        }
        try {
            academicController.scheduleExam(subject, type, dt, scopeField.getText());
            scopeField.clear();
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
        }
    }

    public void refreshExams() {
        List<Subject> subjects = academicController.getAllSubjects();
        Map<Integer, Subject> subMap = new HashMap<>();
        for (Subject s : subjects) {
            subMap.put(s.getSubjectId(), s);
        }

        Subject prev = subjectCombo.getValue();
        subjectCombo.getItems().setAll(subjects);
        if (prev != null) {
            subjects.stream()
                    .filter(s -> s.getSubjectId() == prev.getSubjectId())
                    .findFirst()
                    .ifPresentOrElse(subjectCombo::setValue, () -> {
                        if (!subjects.isEmpty()) {
                            subjectCombo.getSelectionModel().selectFirst();
                        }
                    });
        } else if (!subjects.isEmpty()) {
            subjectCombo.getSelectionModel().selectFirst();
        }

        countdownCardsFlow.getChildren().clear();
        liveCardUpdaters.clear();

        List<ExamSchedule> exams = academicController.getAllExams();
        for (ExamSchedule exam : exams) {
            VBox card = new VBox(8);
            card.setPrefWidth(345);
            boolean isHighlighted = highlightedExamId != null && highlightedExamId == exam.getExamId();
            card.getStyleClass().add(isHighlighted ? "subcard-selected" : "subcard-interactive");
            Subject sub = subMap.get(exam.getSubjectId());
            String accent = sub != null ? sub.getColorBadge() : "#7C4D33";
            if (!isHighlighted) {
                card.setStyle("-fx-border-width: 1 1 1 5; -fx-border-color: #DFD3C3 #DFD3C3 #DFD3C3 " + accent + ";");
            }

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label courseLbl = new Label(sub != null ? sub.getCourseCode() : "Subject");
            courseLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: " + accent + ";");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label urgencyBadge = new Label();
            top.getChildren().addAll(courseLbl, sp, urgencyBadge);

            Label typeTitle = new Label(exam.getExamType());
            typeTitle.getStyleClass().add("item-heading");

            Label dateLbl = new Label(exam.getExamDateTime() != null ? exam.getExamDateTime().format(EXAM_FMT) : "");
            dateLbl.getStyleClass().add("card-subtitle");

            Label liveTimerLbl = new Label();
            liveTimerLbl.getStyleClass().add("countdown-mono");

            Label scopeLbl = new Label("Scope: " + (exam.getSyllabusScope() != null && !exam.getSyllabusScope().isBlank()
                    ? exam.getSyllabusScope()
                    : "Comprehensive"));
            scopeLbl.getStyleClass().add("card-subtitle");
            scopeLbl.setWrapText(true);

            Runnable tickUpdater = () -> {
                if (exam.isCompleted()) {
                    urgencyBadge.setText("COMPLETED");
                    urgencyBadge.getStyleClass().setAll("badge-neutral");
                    liveTimerLbl.setText("Completed");
                } else {
                    UrgencyLevel level = exam.determineUrgencyLevel();
                    urgencyBadge.setText(level.name());
                    urgencyBadge.getStyleClass().setAll(switch (level) {
                        case GREEN -> "badge-green";
                        case ORANGE -> "badge-orange";
                        case RED, TODAY -> "badge-red";
                    });
                    liveTimerLbl.setText(exam.formatRemainingCountdown());
                }
            };
            tickUpdater.run();
            liveCardUpdaters.add(tickUpdater);

            HBox footer = new HBox(8);
            footer.setAlignment(Pos.CENTER_RIGHT);
            if (!exam.isCompleted()) {
                Button doneBtn = new Button("Mark Completed");
                doneBtn.getStyleClass().add("btn-secondary");
                doneBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
                doneBtn.setOnAction(e -> academicController.markExamCompleted(exam.getExamId()));
                footer.getChildren().add(doneBtn);
            }
            Button deleteBtn = new Button("Delete");
            deleteBtn.getStyleClass().add("btn-danger");
            deleteBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            deleteBtn.setOnAction(e -> academicController.deleteExam(exam.getExamId()));
            footer.getChildren().add(deleteBtn);

            card.getChildren().addAll(top, typeTitle, dateLbl, liveTimerLbl, scopeLbl, footer);
            card.setOnMouseClicked(e -> openExamDetailModal(exam, sub));
            countdownCardsFlow.getChildren().add(card);
        }

        if (countdownCardsFlow.getChildren().isEmpty()) {
            Label empty = new Label("No exams scheduled yet.");
            empty.getStyleClass().add("card-subtitle");
            countdownCardsFlow.getChildren().add(empty);
        }
    }

    private void openExamDetailModal(ExamSchedule exam, Subject subject) {
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            modal.initOwner(getScene().getWindow());
        }
        modal.setTitle("Exam Details & Scope");

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Label heading = new Label((subject != null ? subject.getCourseCode() + " — " : "") + exam.getExamType());
        heading.getStyleClass().add("modal-title");

        TextField typeInput = new TextField(exam.getExamType());
        LocalDateTime initialDt = exam.getExamDateTime() != null ? exam.getExamDateTime() : LocalDateTime.now().plusDays(7);
        DatePicker dateInput = new DatePicker(initialDt.toLocalDate());
        Spinner<Integer> hrSpin = new Spinner<>(0, 23, initialDt.getHour());
        Spinner<Integer> minSpin = new Spinner<>(0, 59, initialDt.getMinute(), 5);
        hrSpin.setPrefWidth(78);
        minSpin.setPrefWidth(78);

        HBox dtRow = new HBox(8, dateInput, new Label("at"), hrSpin, new Label(":"), minSpin);
        dtRow.setAlignment(Pos.CENTER_LEFT);

        TextArea scopeArea = new TextArea(exam.getSyllabusScope());
        scopeArea.setWrapText(true);
        scopeArea.setPrefRowCount(3);

        Label modalErr = new Label();
        modalErr.getStyleClass().add("validation-error");
        modalErr.setVisible(false);
        modalErr.setManaged(false);

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);

        Button delBtn = new Button("Delete Exam");
        delBtn.getStyleClass().add("btn-danger");
        delBtn.setOnAction(e -> {
            academicController.deleteExam(exam.getExamId());
            modal.close();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        if (!exam.isCompleted()) {
            Button markDoneBtn = new Button("Mark Completed");
            markDoneBtn.getStyleClass().add("btn-success");
            markDoneBtn.setOnAction(e -> {
                academicController.markExamCompleted(exam.getExamId());
                modal.close();
            });
            footer.getChildren().addAll(delBtn, spacer, markDoneBtn);
        } else {
            footer.getChildren().addAll(delBtn, spacer);
        }

        Button saveBtn = new Button("Save Updates");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setOnAction(e -> {
            LocalDate d = dateInput.getValue();
            if (d == null || typeInput.getText() == null || typeInput.getText().isBlank()) {
                modalErr.setText("Exam type and valid date are required.");
                modalErr.setVisible(true);
                modalErr.setManaged(true);
                return;
            }
            exam.setExamType(typeInput.getText().trim());
            exam.setExamDateTime(LocalDateTime.of(d, LocalTime.of(hrSpin.getValue(), minSpin.getValue())));
            exam.setSyllabusScope(scopeArea.getText());
            try {
                academicController.updateExam(exam);
                modal.close();
            } catch (IllegalArgumentException ex) {
                modalErr.setText(ex.getMessage());
                modalErr.setVisible(true);
                modalErr.setManaged(true);
            }
        });

        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-secondary");
        closeBtn.setOnAction(e -> modal.close());

        footer.getChildren().addAll(saveBtn, closeBtn);

        root.getChildren().addAll(
                heading,
                new Label("Exam Type:"), typeInput,
                new Label("Scheduled Date & Time:"), dtRow,
                new Label("Syllabus Scope & Notes:"), scopeArea,
                modalErr,
                footer
        );

        Scene scene = new Scene(root, 500, 420);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void clearError() {
        examDatePicker.getStyleClass().remove("input-invalid");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    @Override
    public void onAcademicDataChanged() {
        refreshExams();
    }
}
