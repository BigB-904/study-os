package com.studyos.ui;

import com.studyos.bl.model.SyncSummaryDTO;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.format.DateTimeFormatter;

public class ClassroomSyncDialog {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ClassroomSyncDialog() {
    }

    public static void showSummary(Window owner, SyncSummaryDTO summary) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.WINDOW_MODAL);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Google Classroom Sync Summary");

        VBox root = new VBox(14);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Label statusBadge = new Label(summary.isSuccess() ? "SYNC COMPLETED" : "SYNC FAILED");
        statusBadge.getStyleClass().add(summary.isSuccess() ? "badge-green" : "badge-red");

        Label headline = new Label(summary.getStatusMessage());
        headline.setWrapText(true);
        headline.getStyleClass().add("item-heading");

        GridPane metricsGrid = new GridPane();
        metricsGrid.setHgap(14);
        metricsGrid.setVgap(10);
        metricsGrid.add(metricBox("Courses Checked", String.valueOf(summary.getCoursesScanned())), 0, 0);
        metricsGrid.add(metricBox("Items Fetched", String.valueOf(summary.getTotalFetched())), 1, 0);
        metricsGrid.add(metricBox("New Deadlines", String.valueOf(summary.getInsertedCount())), 2, 0);
        metricsGrid.add(metricBox("Updated Items", String.valueOf(summary.getUpdatedCount())), 3, 0);

        Label logHeader = new Label("Sync Activity Log ("
                + (summary.getSyncedAt() != null ? summary.getSyncedAt().format(FMT) : "") + "):");
        logHeader.getStyleClass().add("section-label-bold");

        ListView<String> logList = new ListView<>();
        logList.getItems().addAll(summary.getActivityLog());
        logList.setPrefHeight(170);
        VBox.setVgrow(logList, Priority.ALWAYS);

        HBox footer = new HBox();
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setOnAction(e -> dialog.close());
        footer.getChildren().add(closeBtn);

        root.getChildren().addAll(statusBadge, headline, metricsGrid, logHeader, logList, footer);

        Scene scene = new Scene(root, 580, 420);
        GoogleOAuthDialog.applyStylesheet(scene);
        dialog.setScene(scene);
        dialog.showAndWait();
    }

    private static VBox metricBox(String label, String value) {
        VBox box = new VBox(4);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.getStyleClass().add("subcard");
        Label valLbl = new Label(value);
        valLbl.getStyleClass().add("stat-value");
        Label txtLbl = new Label(label);
        txtLbl.getStyleClass().add("card-subtitle");
        box.getChildren().addAll(valLbl, txtLbl);
        return box;
    }
}
