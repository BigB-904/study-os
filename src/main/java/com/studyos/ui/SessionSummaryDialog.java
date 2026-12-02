package com.studyos.ui;

import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.model.SessionSummaryDTO;
import com.studyos.bl.model.StudySession;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

public class SessionSummaryDialog {

    private SessionSummaryDialog() {
    }

    public static void showModal(Window owner, WorkspaceController workspaceController, boolean endActiveIfPresent) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.WINDOW_MODAL);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Study Session & Daily Summary");

        final SessionSummaryDTO[] currentMetrics = new SessionSummaryDTO[]{
                endActiveIfPresent && workspaceController.hasActiveSession()
                        ? workspaceController.endActiveSessionAndSave("Completed focused study session.")
                        : workspaceController.buildCurrentSummaryPreview()
        };

        VBox root = new VBox(14);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        HBox topRow = new HBox(12);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Daily Study & Focus Summary");
        title.getStyleClass().add("modal-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label sessionStateBadge = new Label(endActiveIfPresent
                ? "SESSION LOGGED"
                : (workspaceController.hasActiveSession() ? "FOCUS ACTIVE" : "DAILY SNAPSHOT"));
        sessionStateBadge.getStyleClass().add(endActiveIfPresent ? "badge-green" : "badge-neutral");
        topRow.getChildren().addAll(title, spacer, sessionStateBadge);

        GridPane kpiGrid = new GridPane();
        kpiGrid.setHgap(12);
        kpiGrid.setVgap(10);

        Label sessionsVal = new Label();
        Label focusVal = new Label();
        Label scoreVal = new Label();
        Label tasksVal = new Label();

        kpiGrid.add(createKpiCard("Total Study Sessions", sessionsVal), 0, 0);
        kpiGrid.add(createKpiCard("Total Focus Time", focusVal), 1, 0);
        kpiGrid.add(createKpiCard("Productivity Score", scoreVal), 2, 0);
        kpiGrid.add(createKpiCard("Tasks Completed", tasksVal), 3, 0);

        Label zeroActivityBanner = new Label("No active study tasks logged for this session. Remember to launch a workspace or check off topics as you work!");
        zeroActivityBanner.getStyleClass().addAll("alert-panel", "alert-panel-header");
        zeroActivityBanner.setWrapText(true);
        zeroActivityBanner.setMaxWidth(Double.MAX_VALUE);

        HBox middleSplit = new HBox(16);
        VBox.setVgrow(middleSplit, Priority.ALWAYS);

        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Subject");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Tasks");
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("Completed vs Assigned Tasks by Subject");
        barChart.setAnimated(false);
        barChart.setLegendVisible(true);
        barChart.setPrefHeight(250);
        HBox.setHgrow(barChart, Priority.ALWAYS);

        VBox alertsCard = new VBox(8);
        alertsCard.setPrefWidth(300);
        alertsCard.getStyleClass().add("alert-panel");
        Label alertsHeader = new Label("Upcoming Deadlines (Next 48 Hours)");
        alertsHeader.getStyleClass().add("alert-panel-header");
        ListView<String> alertsList = new ListView<>();
        VBox.setVgrow(alertsList, Priority.ALWAYS);
        alertsCard.getChildren().addAll(alertsHeader, alertsList);

        middleSplit.getChildren().addAll(barChart, alertsCard);

        HBox noteAndSaveBar = new HBox(10);
        noteAndSaveBar.setAlignment(Pos.CENTER_LEFT);
        TextField notesField = new TextField();
        notesField.setPromptText("Add reflection notes for this study session...");
        HBox.setHgrow(notesField, Priority.ALWAYS);

        Label feedbackLbl = new Label();
        feedbackLbl.getStyleClass().add("validation-success");

        Runnable refreshUi = () -> {
            SessionSummaryDTO dto = currentMetrics[0];
            StudySession focused = dto.getFocusedSession();
            sessionsVal.setText(String.valueOf(dto.getTotalSessionsCount()));
            focusVal.setText(dto.getTotalFocusMinutes() + " min");
            double shownScore = focused != null ? focused.getProductivityScore() : dto.getAverageProductivityScore();
            scoreVal.setText(String.format("%.1f / 100", shownScore));
            int totalTasks = dto.getCompletedTasksCount() + dto.getPendingTasksCount() + dto.getOverdueTasksCount();
            tasksVal.setText(dto.getCompletedTasksCount() + " / " + totalTasks
                    + (dto.getOverdueTasksCount() > 0 ? " (" + dto.getOverdueTasksCount() + " overdue)" : ""));

            boolean zeroCompleted = (focused != null && focused.getCompletedTasks() == 0)
                    || dto.getCompletedTasksCount() == 0;
            zeroActivityBanner.setVisible(zeroCompleted);
            zeroActivityBanner.setManaged(zeroCompleted);

            barChart.getData().clear();
            XYChart.Series<String, Number> doneSeries = new XYChart.Series<>();
            doneSeries.setName("Completed");
            XYChart.Series<String, Number> totalSeries = new XYChart.Series<>();
            totalSeries.setName("Total Assigned");
            for (Map.Entry<String, Integer> entry : dto.getTotalTasksBySubject().entrySet()) {
                String code = entry.getKey();
                doneSeries.getData().add(new XYChart.Data<>(code, dto.getCompletedTasksBySubject().getOrDefault(code, 0)));
                totalSeries.getData().add(new XYChart.Data<>(code, entry.getValue()));
            }
            barChart.getData().add(doneSeries);
            barChart.getData().add(totalSeries);

            alertsList.getItems().clear();
            if (dto.getUrgentDeadlines48h().isEmpty()) {
                alertsList.getItems().add("All clear — no deadlines due in the next 48 hours.");
            } else {
                alertsList.getItems().addAll(dto.getUrgentDeadlines48h());
            }
        };
        refreshUi.run();

        Button recordSessionBtn = new Button(workspaceController.hasActiveSession()
                ? "End & Save Session"
                : "Log Study Session");
        recordSessionBtn.getStyleClass().add("btn-success");
        if (endActiveIfPresent) {
            recordSessionBtn.setDisable(true);
        }
        recordSessionBtn.setOnAction(e -> {
            currentMetrics[0] = workspaceController.endActiveSessionAndSave(notesField.getText());
            sessionStateBadge.setText("SESSION LOGGED");
            sessionStateBadge.getStyleClass().setAll("badge-green");
            recordSessionBtn.setDisable(true);
            feedbackLbl.getStyleClass().setAll("validation-success");
            feedbackLbl.setText("Session #" + currentMetrics[0].getFocusedSession().getSessionId() + " saved.");
            refreshUi.run();
        });

        noteAndSaveBar.getChildren().addAll(notesField, recordSessionBtn);

        HBox bottomBar = new HBox(10);
        bottomBar.setAlignment(Pos.CENTER_RIGHT);
        Region bottomSpacer = new Region();
        HBox.setHgrow(bottomSpacer, Priority.ALWAYS);

        Button exportMdBtn = new Button("Export Markdown (.md)");
        exportMdBtn.getStyleClass().add("btn-secondary");
        exportMdBtn.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Export Study Session Summary");
            chooser.setInitialFileName("StudyOS_Summary_" + LocalDate.now() + ".md");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Markdown Document (*.md)", "*.md"));
            File chosen = chooser.showSaveDialog(dialog);
            if (chosen != null) {
                try {
                    workspaceController.exportMarkdownSummary(currentMetrics[0], chosen.toPath());
                    feedbackLbl.getStyleClass().setAll("validation-success");
                    feedbackLbl.setText("Exported summary to " + chosen.getName());
                } catch (IOException ex) {
                    feedbackLbl.getStyleClass().setAll("validation-error");
                    feedbackLbl.setText("Export failed: " + ex.getMessage());
                }
            }
        });

        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setOnAction(e -> dialog.close());

        bottomBar.getChildren().addAll(feedbackLbl, bottomSpacer, exportMdBtn, closeBtn);

        root.getChildren().addAll(topRow, kpiGrid, zeroActivityBanner, middleSplit, noteAndSaveBar, bottomBar);

        Scene scene = new Scene(root, 860, 560);
        GoogleOAuthDialog.applyStylesheet(scene);
        dialog.setScene(scene);
        dialog.showAndWait();
    }

    private static VBox createKpiCard(String caption, Label valueLabel) {
        VBox card = new VBox(4);
        card.setPadding(new Insets(12, 16, 12, 16));
        card.setPrefWidth(195);
        card.getStyleClass().add("subcard");
        valueLabel.getStyleClass().add("stat-value");
        Label cap = new Label(caption);
        cap.getStyleClass().add("card-subtitle");
        card.getChildren().addAll(valueLabel, cap);
        return card;
    }
}
