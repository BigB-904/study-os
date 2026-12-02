package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.util.List;

public class ResourcePointersView extends VBox implements SubjectChangeListener {
    private static final List<String> CATEGORIES = List.of(
            "Textbooks", "Lecture Slides", "Web References", "Lab Notes"
    );

    private final AcademicController academicController;

    private final ComboBox<Subject> subjectSelector = new ComboBox<>();
    private final TextField labelInput = new TextField();
    private final ComboBox<String> categoryCombo = new ComboBox<>();
    private final TextField pathOrUrlInput = new TextField();
    private final Label errorLabel = new Label();

    private final FlowPane resourceCardsPane = new FlowPane(16, 16);
    private String activeCategoryFilter = "ALL";
    private boolean suppressReload;

    public ResourcePointersView(AcademicController academicController) {
        this.academicController = academicController;
        getStyleClass().add("page-container");

        VBox addCard = new VBox(10);
        addCard.getStyleClass().add("card");

        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label("Subject Study Resources & Reference Links");
        heading.getStyleClass().add("card-title");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        subjectSelector.setPrefWidth(290);
        subjectSelector.setOnAction(e -> {
            if (!suppressReload) {
                renderResources();
            }
        });
        topRow.getChildren().addAll(heading, sp, new Label("Subject:"), subjectSelector);

        HBox formRow = new HBox(10);
        formRow.setAlignment(Pos.CENTER_LEFT);
        labelInput.setPromptText("Resource Title (e.g., Larman Ch. 16 Slides)");
        labelInput.setPrefWidth(230);

        categoryCombo.getItems().addAll(CATEGORIES);
        categoryCombo.setValue(CATEGORIES.get(0));
        categoryCombo.setPrefWidth(150);

        pathOrUrlInput.setPromptText("Local file path or https:// URL...");
        HBox.setHgrow(pathOrUrlInput, Priority.ALWAYS);

        Button browseFileBtn = new Button("Browse File...");
        browseFileBtn.getStyleClass().add("btn-secondary");
        browseFileBtn.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Select Study Resource File");
            File file = chooser.showOpenDialog(getScene() != null ? getScene().getWindow() : null);
            if (file != null) {
                pathOrUrlInput.setText(file.getAbsolutePath());
                if (labelInput.getText() == null || labelInput.getText().isBlank()) {
                    labelInput.setText(file.getName());
                }
            }
        });

        Button saveBtn = new Button("+ Add Resource");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setOnAction(e -> handleAddResource());

        labelInput.textProperty().addListener((obs, o, n) -> clearError());
        pathOrUrlInput.textProperty().addListener((obs, o, n) -> clearError());

        errorLabel.getStyleClass().add("validation-error");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        formRow.getChildren().addAll(labelInput, categoryCombo, pathOrUrlInput, browseFileBtn, saveBtn);
        addCard.getChildren().addAll(topRow, formRow, errorLabel);

        VBox cardsContainer = new VBox(12);
        cardsContainer.getStyleClass().add("card");
        VBox.setVgrow(cardsContainer, Priority.ALWAYS);

        HBox categoryTabs = new HBox(8);
        categoryTabs.setAlignment(Pos.CENTER_LEFT);
        categoryTabs.getChildren().add(filterBtn("All Categories", "ALL"));
        for (String cat : CATEGORIES) {
            categoryTabs.getChildren().add(filterBtn(cat, cat));
        }
        Region tabSp = new Region();
        HBox.setHgrow(tabSp, Priority.ALWAYS);
        Label clickHint = new Label("Click any card to open its file/link, or click a missing link card to relocate it");
        clickHint.getStyleClass().add("card-subtitle");
        categoryTabs.getChildren().addAll(tabSp, clickHint);

        ScrollPane scroll = new ScrollPane(resourceCardsPane);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        cardsContainer.getChildren().addAll(categoryTabs, scroll);

        getChildren().addAll(addCard, cardsContainer);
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

    private Button filterBtn(String caption, String tag) {
        Button btn = new Button(caption);
        btn.getStyleClass().add("btn-secondary");
        btn.setOnAction(e -> {
            activeCategoryFilter = tag;
            renderResources();
        });
        return btn;
    }

    private void handleAddResource() {
        clearError();
        Subject sel = subjectSelector.getValue();
        if (sel == null) {
            showError("Select a subject first.");
            return;
        }
        if (labelInput.getText() == null || labelInput.getText().isBlank()) {
            labelInput.getStyleClass().add("input-invalid");
            showError("Resource label is required.");
            return;
        }
        if (pathOrUrlInput.getText() == null || pathOrUrlInput.getText().isBlank()) {
            pathOrUrlInput.getStyleClass().add("input-invalid");
            showError("Select a local file or enter a valid URL.");
            return;
        }
        try {
            academicController.addResourcePointer(
                    sel.getSubjectId(),
                    labelInput.getText(),
                    categoryCombo.getValue(),
                    pathOrUrlInput.getText()
            );
            labelInput.clear();
            pathOrUrlInput.clear();
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
        }
    }

    private void reloadSubjects() {
        List<Subject> subjects = academicController.getAllSubjects();
        Subject prev = subjectSelector.getValue();
        suppressReload = true;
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
        suppressReload = false;
        renderResources();
    }

    private void renderResources() {
        resourceCardsPane.getChildren().clear();
        Subject selected = subjectSelector.getValue();
        if (selected == null) {
            return;
        }

        List<SubjectResource> resources = academicController.getResourcesBySubject(selected.getSubjectId());
        for (SubjectResource res : resources) {
            if (!"ALL".equals(activeCategoryFilter) && !activeCategoryFilter.equalsIgnoreCase(res.getCategoryTag())) {
                continue;
            }
            boolean readable = res.verifyDiskReadability();

            VBox card = new VBox(8);
            card.setPrefWidth(355);
            card.getStyleClass().add(readable ? "subcard-interactive" : "subcard-broken");

            HBox topBadges = new HBox(8);
            topBadges.setAlignment(Pos.CENTER_LEFT);
            Label catBadge = new Label(res.getCategoryTag());
            catBadge.getStyleClass().add("badge-blue");

            Label extBadge = new Label(res.getFileExtension());
            extBadge.getStyleClass().add("badge-purple");

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            Label healthBadge = new Label(readable ? "VERIFIED" : "BROKEN LINK");
            healthBadge.getStyleClass().add(readable ? "badge-green" : "badge-red");
            topBadges.getChildren().addAll(catBadge, extBadge, sp, healthBadge);

            Label titleLbl = new Label(res.getLabel());
            titleLbl.getStyleClass().add("item-heading");
            titleLbl.setWrapText(true);

            Label pathLbl = new Label(res.getCanonicalPath());
            pathLbl.getStyleClass().add("card-subtitle");
            pathLbl.setWrapText(true);

            HBox btnBar = new HBox(8);
            btnBar.setAlignment(Pos.CENTER_RIGHT);

            Button openBtn = new Button("Open");
            openBtn.getStyleClass().add("btn-primary");
            openBtn.setDisable(!readable);
            openBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            openBtn.setOnAction(e -> academicController.openResourceAsync(res,
                    err -> Platform.runLater(() -> showError(err))));

            Button relocateBtn = new Button("Relocate...");
            relocateBtn.getStyleClass().add("btn-secondary");
            relocateBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            relocateBtn.setOnAction(e -> openRelocateModal(res));

            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            delBtn.setOnAction(e -> academicController.deleteResourcePointer(res.getResourceId()));

            btnBar.getChildren().addAll(openBtn, relocateBtn, delBtn);
            card.getChildren().addAll(topBadges, titleLbl, pathLbl, btnBar);
            card.setOnMouseClicked(e -> {
                if (readable) {
                    academicController.openResourceAsync(res,
                            err -> Platform.runLater(() -> showError(err)));
                } else {
                    openRelocateModal(res);
                }
            });
            resourceCardsPane.getChildren().add(card);
        }

        if (resourceCardsPane.getChildren().isEmpty()) {
            Label empty = new Label("No study resources found for this category.");
            empty.getStyleClass().add("card-subtitle");
            resourceCardsPane.getChildren().add(empty);
        }
    }

    private void openRelocateModal(SubjectResource resource) {
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            modal.initOwner(getScene().getWindow());
        }
        modal.setTitle("Relocate Resource — " + resource.getLabel());

        VBox root = new VBox(12);
        root.setPadding(new Insets(18));
        root.getStyleClass().add("card");

        Label info = new Label("Select the updated file path or web URL for this study resource:");
        info.getStyleClass().add("section-label-bold");

        TextField newPathField = new TextField(resource.getCanonicalPath());
        Button browseBtn = new Button("Browse Replacement File...");
        browseBtn.getStyleClass().add("btn-secondary");
        browseBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Locate Moved Study File");
            File f = fc.showOpenDialog(modal);
            if (f != null) {
                newPathField.setText(f.getAbsolutePath());
            }
        });

        Label err = new Label();
        err.getStyleClass().add("validation-error");
        err.setVisible(false);
        err.setManaged(false);

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add("btn-secondary");
        cancel.setOnAction(e -> modal.close());

        Button save = new Button("Verify & Update Path");
        save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            try {
                academicController.relocateResourcePointer(resource.getResourceId(), newPathField.getText());
                modal.close();
            } catch (IllegalArgumentException ex) {
                err.setText(ex.getMessage());
                err.setVisible(true);
                err.setManaged(true);
            }
        });
        footer.getChildren().addAll(cancel, save);

        root.getChildren().addAll(info, newPathField, browseBtn, err, footer);
        Scene scene = new Scene(root, 480, 250);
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
        labelInput.getStyleClass().remove("input-invalid");
        pathOrUrlInput.getStyleClass().remove("input-invalid");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    @Override
    public void onAcademicDataChanged() {
        reloadSubjects();
    }
}
