package com.studyos.ui;

import com.studyos.bl.controller.ClassroomSyncController;
import com.studyos.bl.model.GoogleAuthToken;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

public class GoogleOAuthDialog {

    private GoogleOAuthDialog() {
    }

    public static Optional<GoogleAuthToken> showConsentModal(Window owner, ClassroomSyncController classroomSyncController) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.WINDOW_MODAL);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Connect Google Classroom Account");
        dialog.setResizable(false);

        final GoogleAuthToken[] resultHolder = new GoogleAuthToken[1];

        VBox root = new VBox(14);
        root.setPadding(new Insets(22));
        root.getStyleClass().add("card");

        Label badge = new Label("Google Account Authorization");
        badge.getStyleClass().add("badge-neutral");

        Label title = new Label("Sign in with Google Classroom");
        title.getStyleClass().add("modal-title");

        Label subtitle = new Label("Grant Study OS read-only access to import your active courses and upcoming coursework deadlines.");
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("card-subtitle");

        TextField urlPreview = new TextField(classroomSyncController.buildGoogleConsentUrl());
        urlPreview.setEditable(false);
        urlPreview.getStyleClass().add("code-preview-field");

        Label emailLabel = new Label("University Email:");
        emailLabel.getStyleClass().add("section-label-bold");
        TextField emailField = new TextField("student@nu.edu.pk");
        emailField.setPromptText("student@nu.edu.pk");

        VBox scopesBox = new VBox(6);
        scopesBox.getStyleClass().add("scope-box");
        Label scopeHeader = new Label("Requested Classroom Permissions:");
        scopeHeader.getStyleClass().add("section-label-bold");
        Label scope1 = new Label("• View your enrolled Google Classroom courses");
        Label scope2 = new Label("• View coursework titles, descriptions, and due dates");
        Label scope3 = new Label("• Store encrypted session credentials locally on this device");
        scopesBox.getChildren().addAll(scopeHeader, scope1, scope2, scope3);

        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("validation-error");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        emailField.textProperty().addListener((obs, oldVal, newVal) -> {
            emailField.getStyleClass().remove("input-invalid");
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
        });

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button denyBtn = new Button("Deny");
        denyBtn.getStyleClass().add("btn-danger");
        denyBtn.setOnAction(e -> dialog.close());

        Button allowBtn = new Button("Allow & Connect");
        allowBtn.getStyleClass().add("btn-primary");
        allowBtn.setOnAction(e -> {
            String email = emailField.getText() != null ? emailField.getText().trim() : "";
            if (email.isBlank() || !email.contains("@")) {
                emailField.getStyleClass().add("input-invalid");
                errorLabel.setText("Enter a valid academic email address (e.g., student@nu.edu.pk).");
                errorLabel.setVisible(true);
                errorLabel.setManaged(true);
                return;
            }
            try {
                String authCode = "4/0AfJohX_" + UUID.randomUUID().toString().substring(0, 8) + ":" + email;
                resultHolder[0] = classroomSyncController.authorizeGoogleAccount(authCode);
                dialog.close();
            } catch (IOException ex) {
                errorLabel.setText(ex.getMessage());
                errorLabel.setVisible(true);
                errorLabel.setManaged(true);
            }
        });

        actions.getChildren().addAll(spacer, denyBtn, allowBtn);
        root.getChildren().addAll(badge, title, subtitle, urlPreview, new Separator(),
                emailLabel, emailField, scopesBox, errorLabel, actions);

        Scene scene = new Scene(root, 500, 440);
        applyStylesheet(scene);
        dialog.setScene(scene);
        dialog.showAndWait();

        return Optional.ofNullable(resultHolder[0]);
    }

    static void applyStylesheet(Scene scene) {
        var url = GoogleOAuthDialog.class.getResource("/css/studyos.css");
        if (url != null) {
            scene.getStylesheets().add(url.toExternalForm());
        }
    }
}
