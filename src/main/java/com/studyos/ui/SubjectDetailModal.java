package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.ExamSchedule;
import com.studyos.bl.model.StudyTask;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import com.studyos.bl.model.TaskStatus;
import com.studyos.bl.model.UrgencyLevel;
import com.studyos.bl.model.WorkspaceProfile;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public final class SubjectDetailModal {
    private static final DateTimeFormatter EXAM_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    private SubjectDetailModal() {
    }

    public static void show(Window owner,
                            Subject subject,
                            AcademicController academicController,
                            WorkspaceController workspaceController,
                            NavigationRouter router,
                            Runnable onTimerStateChanged) {
        if (subject == null) {
            return;
        }

        Subject hydrated = academicController.getSubjectWithTopics(subject.getSubjectId());
        Subject activeSubject = hydrated != null ? hydrated : subject;
        List<StudyTask> subjectTasks = academicController.getAllTasks().stream()
                .filter(t -> t.getSubjectId() != null && t.getSubjectId() == activeSubject.getSubjectId())
                .toList();
        List<ExamSchedule> subjectExams = academicController.getAllExams().stream()
                .filter(ex -> ex.getSubjectId() == activeSubject.getSubjectId() && !ex.isCompleted())
                .toList();
        List<SubjectResource> resources = academicController.getResourcesBySubject(activeSubject.getSubjectId());
        Optional<AcademicPerson> instructorOpt = academicController.getAllAcademicContacts().stream()
                .filter(p -> activeSubject.getInstructorId() != null && p.getPersonId() == activeSubject.getInstructorId())
                .findFirst();
        Optional<WorkspaceProfile> linkedWorkspace = workspaceController.getAllWorkspaces().stream()
                .filter(ws -> ws.getSubjectId() != null && ws.getSubjectId() == activeSubject.getSubjectId())
                .findFirst();

        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (owner != null) {
            modal.initOwner(owner);
        }
        modal.setTitle(activeSubject.getCourseCode() + " — Course Overview");

        VBox root = new VBox(14);
        root.setPadding(new Insets(22));
        root.getStyleClass().add("card");

        HBox badgeBar = new HBox(10);
        badgeBar.setAlignment(Pos.CENTER_LEFT);
        Label codePill = new Label(activeSubject.getCourseCode());
        codePill.getStyleClass().add("subject-pill");
        codePill.setStyle("-fx-background-color: " + activeSubject.getColorBadge() + ";");
        Label creditLbl = new Label(activeSubject.getCreditHours() + " Credit Hours");
        creditLbl.getStyleClass().add("card-subtitle");
        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        Button editSubjectBtn = new Button("Edit Subject");
        editSubjectBtn.getStyleClass().add("btn-secondary");
        editSubjectBtn.setOnAction(e -> {
            modal.close();
            if (router != null) {
                router.openSubjectEditor(subject);
            }
        });
        badgeBar.getChildren().addAll(codePill, creditLbl, topSpacer, editSubjectBtn);

        Label titleLbl = new Label(activeSubject.getTitle());
        titleLbl.getStyleClass().add("modal-title");
        titleLbl.setWrapText(true);

        VBox instructorBox = new VBox(4);
        instructorBox.getStyleClass().add("subcard");
        if (instructorOpt.isPresent()) {
            AcademicPerson inst = instructorOpt.get();
            HBox instTop = new HBox(10);
            instTop.setAlignment(Pos.CENTER_LEFT);
            Label instrName = new Label(inst.getName() + " (" + inst.getRoleCategory() + ")");
            instrName.getStyleClass().add("section-label-bold");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Button copyEmailBtn = new Button("Copy Email");
            copyEmailBtn.getStyleClass().add("btn-secondary");
            copyEmailBtn.setOnAction(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(inst.getEmail());
                Clipboard.getSystemClipboard().setContent(content);
                copyEmailBtn.setText("Copied!");
            });
            instTop.getChildren().addAll(instrName, sp, copyEmailBtn);

            Label instrLoc = new Label(inst.getLocationSummary() + " • " + inst.getEmail());
            instrLoc.getStyleClass().add("card-subtitle");
            instructorBox.getChildren().addAll(instTop, instrLoc);
        } else {
            Label unassigned = new Label("Instructor: Not yet assigned");
            unassigned.getStyleClass().add("card-subtitle");
            instructorBox.getChildren().add(unassigned);
        }

        VBox masteryBox = new VBox(6);
        masteryBox.getStyleClass().add("subcard");
        double pct = activeSubject.calculateOutlineProgress();
        Label masteryLbl = new Label(String.format("Semester Outline Mastery: %.0f%% (%d topics)",
                pct, activeSubject.getSyllabusTopics().size()));
        masteryLbl.getStyleClass().add("section-label-bold");
        ProgressBar pb = new ProgressBar(pct / 100.0);
        pb.setMaxWidth(Double.MAX_VALUE);
        long verifiedRes = resources.stream().filter(SubjectResource::verifyDiskReadability).count();
        Label resSummary = new Label(resources.size() + " study resource(s) linked ("
                + verifiedRes + " verified, " + (resources.size() - verifiedRes) + " needing relocation)");
        resSummary.getStyleClass().add("card-subtitle");
        masteryBox.getChildren().addAll(masteryLbl, pb, resSummary);

        VBox detailLists = new VBox(10);
        Label tasksHeader = new Label("Linked Study Tasks (" + subjectTasks.size() + "):");
        tasksHeader.getStyleClass().add("section-label-bold");
        detailLists.getChildren().add(tasksHeader);

        if (subjectTasks.isEmpty()) {
            Label none = new Label("No tasks currently linked to this subject.");
            none.getStyleClass().add("card-subtitle");
            detailLists.getChildren().add(none);
        } else {
            for (StudyTask t : subjectTasks) {
                HBox tRow = new HBox(8);
                tRow.setAlignment(Pos.CENTER_LEFT);
                tRow.getStyleClass().add("row-item-interactive");
                Label desc = new Label(t.getDescription());
                if (t.getStatus() == TaskStatus.COMPLETED) {
                    desc.getStyleClass().add("card-subtitle");
                }
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                Label st = new Label(t.isOverdue() ? "OVERDUE" : t.getStatus().name());
                st.getStyleClass().add(t.isOverdue() ? "badge-red"
                        : (t.getStatus() == TaskStatus.COMPLETED ? "badge-green" : "badge-orange"));
                tRow.getChildren().addAll(desc, sp, st);
                tRow.setOnMouseClicked(ev -> {
                    TaskEditModal.show(modal, academicController, t);
                    modal.close();
                });
                detailLists.getChildren().add(tRow);
            }
        }

        Label examsHeader = new Label("Upcoming Exams (" + subjectExams.size() + "):");
        examsHeader.getStyleClass().add("section-label-bold");
        detailLists.getChildren().add(examsHeader);

        if (subjectExams.isEmpty()) {
            Label noEx = new Label("No upcoming exams scheduled for this subject.");
            noEx.getStyleClass().add("card-subtitle");
            detailLists.getChildren().add(noEx);
        } else {
            for (ExamSchedule ex : subjectExams) {
                HBox exRow = new HBox(8);
                exRow.setAlignment(Pos.CENTER_LEFT);
                exRow.getStyleClass().add("row-item-interactive");
                Label exTitle = new Label(ex.getExamType() + " • " + ex.getExamDateTime().format(EXAM_FMT));
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                UrgencyLevel level = ex.determineUrgencyLevel();
                Label badge = new Label(ex.formatRemainingCountdown());
                badge.getStyleClass().add(switch (level) {
                    case GREEN -> "badge-green";
                    case ORANGE -> "badge-orange";
                    case RED, TODAY -> "badge-red";
                });
                exRow.getChildren().addAll(exTitle, sp, badge);
                exRow.setOnMouseClicked(ev -> {
                    modal.close();
                    if (router != null) {
                        router.goToExams(ex.getExamId());
                    }
                });
                detailLists.getChildren().add(exRow);
            }
        }

        ScrollPane scroll = new ScrollPane(detailLists);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(175);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        HBox quickLinks = new HBox(10);
        quickLinks.setAlignment(Pos.CENTER_RIGHT);

        Button outlineBtn = new Button("View Outline");
        outlineBtn.getStyleClass().add("btn-secondary");
        outlineBtn.setOnAction(e -> {
            modal.close();
            if (router != null) {
                router.goToOutlines(activeSubject.getSubjectId());
            }
        });

        Button resourcesBtn = new Button("View Resources");
        resourcesBtn.getStyleClass().add("btn-secondary");
        resourcesBtn.setOnAction(e -> {
            modal.close();
            if (router != null) {
                router.goToResources(activeSubject.getSubjectId());
            }
        });

        Button workspaceBtn = new Button(linkedWorkspace.isPresent() ? "Launch Workspace" : "Open Workspaces");
        workspaceBtn.getStyleClass().add("btn-success");
        workspaceBtn.setOnAction(e -> {
            if (linkedWorkspace.isPresent()) {
                List<String> warnings = workspaceController.launchWorkspace(linkedWorkspace.get());
                if (onTimerStateChanged != null) {
                    onTimerStateChanged.run();
                }
                modal.close();
                if (!warnings.isEmpty()) {
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Workspace Launch Notice");
                    alert.setHeaderText("Some workspace items reported OS warnings:");
                    alert.setContentText(String.join("\n", warnings));
                    alert.showAndWait();
                }
            } else {
                modal.close();
                if (router != null) {
                    router.goToWorkspaces(activeSubject.getSubjectId());
                }
            }
        });

        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setOnAction(e -> modal.close());

        Region btnSpacer = new Region();
        HBox.setHgrow(btnSpacer, Priority.ALWAYS);
        quickLinks.getChildren().addAll(outlineBtn, resourcesBtn, workspaceBtn, btnSpacer, closeBtn);

        root.getChildren().addAll(badgeBar, titleLbl, instructorBox, masteryBox, new Separator(), scroll, quickLinks);

        Scene scene = new Scene(root, 610, 540);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }
}
