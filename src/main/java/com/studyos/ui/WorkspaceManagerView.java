package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.model.AppAction;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.UrlAction;
import com.studyos.bl.model.WorkspaceAction;
import com.studyos.bl.model.WorkspaceProfile;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WorkspaceManagerView extends HBox implements SubjectChangeListener {
    private final AcademicController academicController;
    private final WorkspaceController workspaceController;
    private final Runnable onTimerStateChanged;

    private final VBox workspaceCardsList = new VBox(12);
    private final ComboBox<Subject> builderSubjectCombo = new ComboBox<>();
    private final TextField workspaceNameField = new TextField();
    private final TextField appArgsField = new TextField();
    private final TextField urlField = new TextField();
    private final ListView<String> stagedActionsView = new ListView<>();
    private final Label builderErrorLabel = new Label();
    private final Label builderSuccessLabel = new Label();

    private WorkspaceProfile draftWorkspace = new WorkspaceProfile();
    private Integer selectedCardId;

    public WorkspaceManagerView(AcademicController academicController,
                                WorkspaceController workspaceController,
                                Runnable onTimerStateChanged) {
        this.academicController = academicController;
        this.workspaceController = workspaceController;
        this.onTimerStateChanged = onTimerStateChanged;

        getStyleClass().add("page-container");
        setSpacing(16);

        VBox leftPane = new VBox(12);
        leftPane.getStyleClass().add("card");
        HBox.setHgrow(leftPane, Priority.ALWAYS);

        Label listHeader = new Label("Saved Study Workspaces");
        listHeader.getStyleClass().add("card-title");
        Label listSub = new Label("Click a workspace card to inspect or edit it, or click any individual item below to test-open it right away.");
        listSub.getStyleClass().add("card-subtitle");
        listSub.setWrapText(true);

        ScrollPane scroll = new ScrollPane(workspaceCardsList);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        leftPane.getChildren().addAll(listHeader, listSub, scroll);

        VBox rightBuilder = buildWorkspaceBuilderCard();
        rightBuilder.setPrefWidth(440);

        getChildren().addAll(leftPane, rightBuilder);
        academicController.addSubjectChangeListener(this);
        refreshWorkspaces();
    }

    public void focusSubjectWorkspace(Integer subjectId) {
        if (subjectId == null) {
            return;
        }
        builderSubjectCombo.getItems().stream()
                .filter(s -> s.getSubjectId() == subjectId)
                .findFirst()
                .ifPresent(builderSubjectCombo::setValue);

        workspaceController.getAllWorkspaces().stream()
                .filter(ws -> ws.getSubjectId() != null && ws.getSubjectId().equals(subjectId))
                .findFirst()
                .ifPresent(this::loadIntoBuilder);
    }

    private VBox buildWorkspaceBuilderCard() {
        VBox builder = new VBox(10);
        builder.getStyleClass().add("card");

        HBox headerRow = new HBox(8);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Workspace Builder & Inspector");
        title.getStyleClass().add("card-title");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button resetBtn = new Button("New Draft");
        resetBtn.getStyleClass().add("btn-secondary");
        resetBtn.setOnAction(e -> resetBuilderDraft(null));
        headerRow.getChildren().addAll(title, sp, resetBtn);

        workspaceNameField.setPromptText("Workspace Name (e.g., OS Kernel Lab Setup)");
        workspaceNameField.textProperty().addListener((obs, o, n) -> clearMessages());
        builderSubjectCombo.setMaxWidth(Double.MAX_VALUE);

        appArgsField.setPromptText("Optional launch arguments for next desktop app...");
        Button pickAppBtn = new Button("+ Add Desktop App...");
        pickAppBtn.getStyleClass().add("btn-secondary");
        pickAppBtn.setMaxWidth(Double.MAX_VALUE);
        pickAppBtn.setOnAction(e -> {
            clearMessages();
            FileChooser fc = new FileChooser();
            fc.setTitle("Select Desktop Application / Executable");
            File chosen = fc.showOpenDialog(getScene() != null ? getScene().getWindow() : null);
            if (chosen != null) {
                draftWorkspace.createAction("APP", chosen.getAbsolutePath(), appArgsField.getText());
                appArgsField.clear();
                syncStagedList();
            }
        });

        Button pickFolderBtn = new Button("+ Add Study Folder...");
        pickFolderBtn.getStyleClass().add("btn-secondary");
        pickFolderBtn.setMaxWidth(Double.MAX_VALUE);
        pickFolderBtn.setOnAction(e -> {
            clearMessages();
            DirectoryChooser dc = new DirectoryChooser();
            dc.setTitle("Select Study Folder");
            File dir = dc.showDialog(getScene() != null ? getScene().getWindow() : null);
            if (dir != null) {
                draftWorkspace.createAction("DIRECTORY", dir.getAbsolutePath(), null);
                syncStagedList();
            }
        });

        HBox urlRow = new HBox(8);
        urlField.setPromptText("https://classroom.google.com");
        HBox.setHgrow(urlField, Priority.ALWAYS);
        urlField.textProperty().addListener((obs, o, n) -> clearMessages());
        Button addUrlBtn = new Button("+ Add URL");
        addUrlBtn.getStyleClass().add("btn-secondary");
        addUrlBtn.setOnAction(e -> {
            clearMessages();
            String rawUrl = urlField.getText() != null ? urlField.getText().trim() : "";
            UrlAction probe = new UrlAction(0, rawUrl, 1);
            if (!probe.validateTarget()) {
                urlField.getStyleClass().add("input-invalid");
                showError("Enter a valid HTTP or HTTPS URL (e.g., https://classroom.google.com).");
                return;
            }
            draftWorkspace.createAction("URL", rawUrl, null);
            urlField.clear();
            syncStagedList();
        });
        urlRow.getChildren().addAll(urlField, addUrlBtn);

        stagedActionsView.setPrefHeight(155);
        VBox.setVgrow(stagedActionsView, Priority.ALWAYS);

        Button removeActionBtn = new Button("Remove Selected Item");
        removeActionBtn.getStyleClass().add("btn-danger");
        removeActionBtn.setOnAction(e -> {
            int idx = stagedActionsView.getSelectionModel().getSelectedIndex();
            if (idx >= 0 && idx < draftWorkspace.getActions().size()) {
                draftWorkspace.getActions().remove(idx);
                syncStagedList();
            }
        });

        builderErrorLabel.getStyleClass().add("validation-error");
        builderErrorLabel.setWrapText(true);
        builderErrorLabel.setVisible(false);
        builderErrorLabel.setManaged(false);

        builderSuccessLabel.getStyleClass().add("validation-success");
        builderSuccessLabel.setVisible(false);
        builderSuccessLabel.setManaged(false);

        Button saveWsBtn = new Button("Save Workspace");
        saveWsBtn.getStyleClass().add("btn-primary");
        saveWsBtn.setMaxWidth(Double.MAX_VALUE);
        saveWsBtn.setOnAction(e -> {
            clearMessages();
            String name = workspaceNameField.getText();
            if (name == null || name.isBlank()) {
                workspaceNameField.getStyleClass().add("input-invalid");
                showError("Workspace name cannot be blank.");
                return;
            }
            if (draftWorkspace.getActions().isEmpty()) {
                showError("Cannot save a workspace with zero actions. Add at least one App, Folder, or URL.");
                return;
            }
            draftWorkspace.setWorkspaceName(name.trim());
            Subject sel = builderSubjectCombo.getValue();
            draftWorkspace.setSubjectId((sel != null && sel.getSubjectId() > 0) ? sel.getSubjectId() : null);
            try {
                WorkspaceProfile saved = workspaceController.saveWorkspace(draftWorkspace);
                this.selectedCardId = saved.getWorkspaceId();
                resetBuilderDraft("Saved workspace '" + name.trim() + "'.");
            } catch (IllegalArgumentException ex) {
                showError(ex.getMessage());
            }
        });

        builder.getChildren().addAll(
                headerRow,
                new Label("Workspace Name:"), workspaceNameField,
                new Label("Linked Subject:"), builderSubjectCombo,
                new Separator(),
                new Label("1. Desktop Application:"), appArgsField, pickAppBtn,
                new Label("2. Local Folder:"), pickFolderBtn,
                new Label("3. Web Link:"), urlRow,
                new Label("Workspace Items:"), stagedActionsView, removeActionBtn,
                builderErrorLabel, builderSuccessLabel, saveWsBtn
        );
        return builder;
    }

    private void resetBuilderDraft(String successMsg) {
        draftWorkspace = new WorkspaceProfile();
        selectedCardId = null;
        workspaceNameField.clear();
        appArgsField.clear();
        urlField.clear();
        syncStagedList();
        clearMessages();
        refreshWorkspaces();
        if (successMsg != null) {
            builderSuccessLabel.setText(successMsg);
            builderSuccessLabel.setVisible(true);
            builderSuccessLabel.setManaged(true);
        }
    }

    private void loadIntoBuilder(WorkspaceProfile existing) {
        WorkspaceProfile copy = new WorkspaceProfile(
                existing.getWorkspaceId(),
                existing.getSubjectId(),
                existing.getWorkspaceName(),
                existing.getCreatedAt()
        );
        for (WorkspaceAction a : existing.getActions()) {
            String args = (a instanceof AppAction app) ? app.getLaunchArguments() : null;
            copy.createAction(a.getActionType(), a.getTargetPathOrUrl(), args);
        }
        this.draftWorkspace = copy;
        this.selectedCardId = existing.getWorkspaceId();
        workspaceNameField.setText(copy.getWorkspaceName());
        if (copy.getSubjectId() != null) {
            builderSubjectCombo.getItems().stream()
                    .filter(s -> s.getSubjectId() == copy.getSubjectId())
                    .findFirst()
                    .ifPresent(builderSubjectCombo::setValue);
        } else if (!builderSubjectCombo.getItems().isEmpty()) {
            builderSubjectCombo.getSelectionModel().selectFirst();
        }
        syncStagedList();
        clearMessages();
        refreshWorkspaces();
    }

    private void syncStagedList() {
        stagedActionsView.getItems().clear();
        int idx = 1;
        for (WorkspaceAction action : draftWorkspace.getActions()) {
            String suffix = (action instanceof AppAction app && app.getLaunchArguments() != null && !app.getLaunchArguments().isBlank())
                    ? "  (args: " + app.getLaunchArguments() + ")"
                    : "";
            stagedActionsView.getItems().add(idx++ + ". [" + action.getActionType() + "] " + action.getTargetPathOrUrl() + suffix);
        }
    }

    public void refreshWorkspaces() {
        List<Subject> subjects = academicController.getAllSubjects();
        Map<Integer, Subject> subMap = new HashMap<>();
        for (Subject s : subjects) {
            subMap.put(s.getSubjectId(), s);
        }

        Subject prev = builderSubjectCombo.getValue();
        builderSubjectCombo.getItems().clear();
        builderSubjectCombo.getItems().add(new Subject(0, "GEN", "General Workspace", 0, "#6B5B4B", null));
        builderSubjectCombo.getItems().addAll(subjects);
        if (prev != null) {
            builderSubjectCombo.setValue(prev);
        } else {
            builderSubjectCombo.getSelectionModel().selectFirst();
        }

        workspaceCardsList.getChildren().clear();
        List<WorkspaceProfile> workspaces = workspaceController.getAllWorkspaces();
        for (WorkspaceProfile ws : workspaces) {
            VBox card = new VBox(8);
            boolean isSelected = selectedCardId != null && selectedCardId == ws.getWorkspaceId();
            card.getStyleClass().add(isSelected ? "subcard-selected" : "subcard-interactive");

            HBox topRow = new HBox(10);
            topRow.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(ws.getWorkspaceName());
            name.getStyleClass().add("item-heading");

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            if (ws.getSubjectId() != null && subMap.containsKey(ws.getSubjectId())) {
                Subject sub = subMap.get(ws.getSubjectId());
                Label badge = new Label(sub.getCourseCode());
                badge.getStyleClass().add("subject-pill");
                badge.setStyle("-fx-background-color: " + sub.getColorBadge() + ";");
                topRow.getChildren().addAll(name, badge, sp);
            } else {
                topRow.getChildren().addAll(name, sp);
            }

            VBox actionItems = new VBox(5);
            for (WorkspaceAction act : ws.getActions()) {
                HBox actRow = new HBox(8);
                actRow.setAlignment(Pos.CENTER_LEFT);
                actRow.getStyleClass().add("action-chip-row");
                actRow.addEventFilter(MouseEvent.MOUSE_CLICKED, ev -> {
                    ev.consume();
                    workspaceController.launchSingleActionAsync(act,
                            err -> Platform.runLater(() -> showError(err)));
                });

                Label typeTag = new Label(act.getActionType());
                typeTag.getStyleClass().add("badge-neutral");

                Label itemLbl = new Label(act.getTargetPathOrUrl());
                itemLbl.getStyleClass().add("card-subtitle");
                itemLbl.setWrapText(true);
                HBox.setHgrow(itemLbl, Priority.ALWAYS);

                Label testHint = new Label("Test ↗");
                testHint.getStyleClass().add("mastery-pct-label");

                actRow.getChildren().addAll(typeTag, itemLbl, testHint);
                actionItems.getChildren().add(actRow);
            }

            HBox btnBar = new HBox(8);
            btnBar.setAlignment(Pos.CENTER_RIGHT);

            Button editBtn = new Button("Inspect / Edit");
            editBtn.getStyleClass().add("btn-secondary");
            editBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            editBtn.setOnAction(e -> loadIntoBuilder(ws));

            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            delBtn.setOnAction(e -> {
                if (selectedCardId != null && selectedCardId == ws.getWorkspaceId()) {
                    selectedCardId = null;
                }
                workspaceController.deleteWorkspace(ws.getWorkspaceId());
            });

            Button launchBtn = new Button("Launch Workspace & Start Timer");
            launchBtn.getStyleClass().add("btn-success");
            launchBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            launchBtn.setOnAction(e -> {
                List<String> errors = workspaceController.launchWorkspace(ws);
                if (onTimerStateChanged != null) {
                    onTimerStateChanged.run();
                }
                if (!errors.isEmpty()) {
                    Alert alert = new Alert(Alert.AlertType.WARNING);
                    alert.setTitle("Partial Workspace Launch Warning");
                    alert.setHeaderText("Remaining actions completed, but the following targets reported errors:");
                    alert.setContentText(String.join("\n", errors));
                    alert.showAndWait();
                }
            });

            btnBar.getChildren().addAll(editBtn, delBtn, launchBtn);
            card.getChildren().addAll(topRow, actionItems, btnBar);
            card.setOnMouseClicked(e -> loadIntoBuilder(ws));
            workspaceCardsList.getChildren().add(card);
        }

        if (workspaceCardsList.getChildren().isEmpty()) {
            Label empty = new Label("No study workspaces configured yet. Build one on the right.");
            empty.getStyleClass().add("card-subtitle");
            workspaceCardsList.getChildren().add(empty);
        }
    }

    private void showError(String msg) {
        builderErrorLabel.setText(msg);
        builderErrorLabel.setVisible(true);
        builderErrorLabel.setManaged(true);
    }

    private void clearMessages() {
        workspaceNameField.getStyleClass().remove("input-invalid");
        urlField.getStyleClass().remove("input-invalid");
        builderErrorLabel.setVisible(false);
        builderErrorLabel.setManaged(false);
        builderSuccessLabel.setVisible(false);
        builderSuccessLabel.setManaged(false);
    }

    @Override
    public void onAcademicDataChanged() {
        refreshWorkspaces();
    }
}
