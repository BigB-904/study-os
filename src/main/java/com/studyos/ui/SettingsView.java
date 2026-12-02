package com.studyos.ui;

import com.studyos.bl.controller.ClassroomSyncController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.controller.SystemConfigController;
import com.studyos.bl.model.DatabaseConfig;
import com.studyos.bl.model.DatabaseConnectionStatus;
import com.studyos.bl.model.GoogleAuthToken;
import com.studyos.bl.model.SyncSimulationMode;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class SettingsView extends ScrollPane implements SubjectChangeListener {
    private final ClassroomSyncController classroomSyncController;
    private final SystemConfigController systemConfigController;

    private final Label googleStatusBadge = new Label();
    private final Label tokenMetaLabel = new Label();
    private final Button connectGoogleBtn = new Button("Connect Google Account...");
    private final Button disconnectGoogleBtn = new Button("Disconnect");
    private final ComboBox<SyncSimulationMode> simModeCombo = new ComboBox<>();

    private final RadioButton embeddedH2Radio = new RadioButton("Embedded Local Database (Oracle SQL Mode — Zero Setup)");
    private final RadioButton externalOracleRadio = new RadioButton("External Oracle Database Server");

    private final TextField hostField = new TextField();
    private final TextField portField = new TextField();
    private final TextField sidField = new TextField();
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final TextField jdbcUrlPreview = new TextField();
    private final Label dbFeedbackLabel = new Label();

    public SettingsView(ClassroomSyncController classroomSyncController,
                        SystemConfigController systemConfigController) {
        this.classroomSyncController = classroomSyncController;
        this.systemConfigController = systemConfigController;
        setFitToWidth(true);

        VBox container = new VBox(18);
        container.getStyleClass().add("page-container");

        container.getChildren().addAll(buildGoogleAuthCard(), buildDatabaseConfigCard());
        setContent(container);

        loadSavedSettingsIntoForm();
        refreshGoogleState();
    }

    private VBox buildGoogleAuthCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Label heading = new Label("Google Classroom Account & Sync Preferences");
        heading.getStyleClass().add("card-title");

        HBox statusRow = new HBox(12);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        connectGoogleBtn.getStyleClass().add("btn-primary");
        connectGoogleBtn.setOnAction(e -> {
            GoogleOAuthDialog.showConsentModal(
                    getScene() != null ? getScene().getWindow() : null,
                    classroomSyncController
            );
            refreshGoogleState();
        });

        disconnectGoogleBtn.getStyleClass().add("btn-danger");
        disconnectGoogleBtn.setOnAction(e -> {
            classroomSyncController.disconnectGoogleAccount();
            refreshGoogleState();
        });

        statusRow.getChildren().addAll(googleStatusBadge, connectGoogleBtn, disconnectGoogleBtn);
        tokenMetaLabel.getStyleClass().add("card-subtitle");

        HBox simRow = new HBox(12);
        simRow.setAlignment(Pos.CENTER_LEFT);
        Label simLabel = new Label("Sync Network Behavior:");
        simLabel.getStyleClass().add("section-label-bold");
        simModeCombo.getItems().setAll(SyncSimulationMode.values());
        simModeCombo.setValue(classroomSyncController.getSyncSimulationMode());
        simModeCombo.setPrefWidth(290);
        simModeCombo.setOnAction(e -> classroomSyncController.setSyncSimulationMode(simModeCombo.getValue()));
        simRow.getChildren().addAll(simLabel, simModeCombo);

        card.getChildren().addAll(heading, statusRow, tokenMetaLabel, new Separator(), simRow);
        return card;
    }

    private VBox buildDatabaseConfigCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("card");

        Label heading = new Label("Database Storage & Oracle Server Connection");
        heading.getStyleClass().add("card-title");

        ToggleGroup modeGroup = new ToggleGroup();
        embeddedH2Radio.setToggleGroup(modeGroup);
        externalOracleRadio.setToggleGroup(modeGroup);

        VBox radioBox = new VBox(8, embeddedH2Radio, externalOracleRadio);

        GridPane formGrid = new GridPane();
        formGrid.setHgap(12);
        formGrid.setVgap(10);

        hostField.setPromptText("localhost");
        portField.setPromptText("1521");
        sidField.setPromptText("XE or ORCLPDB1");
        usernameField.setPromptText("system");
        passwordField.setPromptText("Database password (encrypted locally)");
        jdbcUrlPreview.setEditable(false);
        jdbcUrlPreview.getStyleClass().add("code-preview-field");
        GridPane.setHgrow(hostField, Priority.ALWAYS);
        GridPane.setHgrow(jdbcUrlPreview, Priority.ALWAYS);

        formGrid.add(new Label("Oracle Host:"), 0, 0);
        formGrid.add(hostField, 1, 0);
        formGrid.add(new Label("Listener Port:"), 2, 0);
        formGrid.add(portField, 3, 0);

        formGrid.add(new Label("SID / Service Name:"), 0, 1);
        formGrid.add(sidField, 1, 1);
        formGrid.add(new Label("Username:"), 2, 1);
        formGrid.add(usernameField, 3, 1);

        formGrid.add(new Label("Password:"), 0, 2);
        formGrid.add(passwordField, 1, 2, 3, 1);

        formGrid.add(new Label("Active JDBC URL:"), 0, 3);
        formGrid.add(jdbcUrlPreview, 1, 3, 3, 1);

        Runnable syncModeInputs = () -> {
            boolean external = externalOracleRadio.isSelected();
            hostField.setDisable(!external);
            portField.setDisable(!external);
            sidField.setDisable(!external);
            usernameField.setDisable(!external);
            passwordField.setDisable(!external);
            updateUrlPreview();
        };

        embeddedH2Radio.setOnAction(e -> syncModeInputs.run());
        externalOracleRadio.setOnAction(e -> syncModeInputs.run());
        hostField.textProperty().addListener((obs, o, n) -> updateUrlPreview());
        portField.textProperty().addListener((obs, o, n) -> updateUrlPreview());
        sidField.textProperty().addListener((obs, o, n) -> updateUrlPreview());

        dbFeedbackLabel.setWrapText(true);
        dbFeedbackLabel.setVisible(false);
        dbFeedbackLabel.setManaged(false);

        HBox actionButtons = new HBox(10);
        actionButtons.setAlignment(Pos.CENTER_LEFT);

        Button testConnBtn = new Button("Test Connection");
        testConnBtn.getStyleClass().add("btn-secondary");
        testConnBtn.setOnAction(e -> {
            try {
                DatabaseConfig candidate = buildCandidateConfig();
                DatabaseConnectionStatus result = systemConfigController.testConnection(candidate, passwordField.getText());
                String feedback = result.getSummaryMessage();
                if (result.isConnected() && result.getDetectedTables() < result.getExpectedTables()) {
                    feedback += " Missing schema tables detected — click 'Initialize Schema' to run the bundled DDL script.";
                }
                showDbFeedback(result.isConnected(), feedback);
            } catch (IllegalArgumentException ex) {
                showDbFeedback(false, ex.getMessage());
            }
        });

        Button initSchemaBtn = new Button("Initialize Schema");
        initSchemaBtn.getStyleClass().add("btn-secondary");
        initSchemaBtn.setOnAction(e -> {
            try {
                int tables = systemConfigController.initializeDatabaseSchema();
                showDbFeedback(true, "Schema verified/initialized (" + tables + "/10 tables active).");
            } catch (RuntimeException ex) {
                showDbFeedback(false, "Schema initialization failed: " + ex.getMessage());
            }
        });

        Button applySaveBtn = new Button("Save & Apply Connection");
        applySaveBtn.getStyleClass().add("btn-primary");
        applySaveBtn.setOnAction(e -> {
            try {
                DatabaseConfig candidate = buildCandidateConfig();
                DatabaseConnectionStatus status = systemConfigController.applyDatabaseConfig(candidate, passwordField.getText());
                String feedback = status.isConnected()
                        ? "Saved encrypted connection settings. " + status.getSummaryMessage()
                        : status.getSummaryMessage();
                if (status.isConnected() && status.getDetectedTables() < status.getExpectedTables()) {
                    feedback += " Click 'Initialize Schema' to create missing Study OS tables.";
                }
                showDbFeedback(status.isConnected(), feedback);
            } catch (IllegalArgumentException ex) {
                showDbFeedback(false, ex.getMessage());
            }
        });

        actionButtons.getChildren().addAll(testConnBtn, initSchemaBtn, applySaveBtn);
        card.getChildren().addAll(heading, radioBox, formGrid, dbFeedbackLabel, actionButtons);
        return card;
    }

    private void loadSavedSettingsIntoForm() {
        DatabaseConfig cfg = systemConfigController.getActiveDatabaseConfig();
        embeddedH2Radio.setSelected(cfg.isEmbeddedOracleMode());
        externalOracleRadio.setSelected(!cfg.isEmbeddedOracleMode());
        hostField.setText(cfg.getHost() != null ? cfg.getHost() : "localhost");
        portField.setText(String.valueOf(cfg.getPort() > 0 ? cfg.getPort() : 1521));
        sidField.setText(cfg.getServiceNameOrSid() != null ? cfg.getServiceNameOrSid() : "XE");
        usernameField.setText(cfg.getUsername() != null ? cfg.getUsername() : "system");
        passwordField.setText(systemConfigController.getDecryptedSavedPassword());

        boolean external = !cfg.isEmbeddedOracleMode();
        hostField.setDisable(!external);
        portField.setDisable(!external);
        sidField.setDisable(!external);
        usernameField.setDisable(!external);
        passwordField.setDisable(!external);
        updateUrlPreview();
    }

    private DatabaseConfig buildCandidateConfig() {
        boolean embedded = embeddedH2Radio.isSelected();
        int port = 1521;
        if (!embedded) {
            try {
                port = Integer.parseInt(portField.getText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Oracle listener port must be a valid integer (e.g., 1521).");
            }
        }
        return new DatabaseConfig(
                hostField.getText(),
                port,
                sidField.getText(),
                embedded ? "sa" : usernameField.getText(),
                "",
                embedded
        );
    }

    private void updateUrlPreview() {
        try {
            DatabaseConfig previewCfg = buildCandidateConfig();
            jdbcUrlPreview.setText(previewCfg.buildJdbcUrl());
        } catch (IllegalArgumentException ex) {
            jdbcUrlPreview.setText("Invalid port number");
        }
    }

    public void refreshGoogleState() {
        if (classroomSyncController.isGoogleConnected()) {
            GoogleAuthToken tok = classroomSyncController.getConnectedToken();
            googleStatusBadge.setText("Connected: " + tok.getAccountEmail());
            googleStatusBadge.getStyleClass().setAll("badge-green");
            connectGoogleBtn.setText("Reconnect Account");
            disconnectGoogleBtn.setDisable(false);
            String cipherPreview = tok.getEncryptedRefreshToken();
            if (cipherPreview != null && cipherPreview.length() > 28) {
                cipherPreview = cipherPreview.substring(0, 28) + "...";
            }
            tokenMetaLabel.setText("Session ID: " + tok.getTokenId()
                    + " • Encrypted Refresh Token: " + cipherPreview);
        } else {
            googleStatusBadge.setText("Disconnected");
            googleStatusBadge.getStyleClass().setAll("badge-orange");
            connectGoogleBtn.setText("Connect Google Account...");
            disconnectGoogleBtn.setDisable(true);
            tokenMetaLabel.setText("Connect your university Google account to synchronize Classroom coursework.");
        }
    }

    private void showDbFeedback(boolean success, String message) {
        dbFeedbackLabel.getStyleClass().setAll(success ? "validation-success" : "validation-error");
        dbFeedbackLabel.setText(message);
        dbFeedbackLabel.setVisible(true);
        dbFeedbackLabel.setManaged(true);
    }

    @Override
    public void onAcademicDataChanged() {
        refreshGoogleState();
    }

    @Override
    public void onGoogleAccountStatusChanged(GoogleAuthToken token) {
        refreshGoogleState();
    }
}
