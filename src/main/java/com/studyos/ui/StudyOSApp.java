package com.studyos.ui;

import com.studyos.bl.controller.ControllerRegistry;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class StudyOSApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        if (!ControllerRegistry.isInitialized()) {
            throw new IllegalStateException("Study OS must be started via com.studyos.Launcher.");
        }

        ControllerRegistry.getEventBus().setUiThreadDispatcher(action -> {
            if (Platform.isFxApplicationThread()) {
                action.run();
            } else {
                Platform.runLater(action);
            }
        });

        MainShellView shell = new MainShellView(
                ControllerRegistry.getAcademicController(),
                ControllerRegistry.getWorkspaceController(),
                ControllerRegistry.getClassroomSyncController(),
                ControllerRegistry.getSystemConfigController(),
                ControllerRegistry.getEventBus()
        );

        Scene scene = new Scene(shell, 1280, 760);
        GoogleOAuthDialog.applyStylesheet(scene);

        primaryStage.setTitle("Study OS — Desktop Academic Command Center");
        primaryStage.setMinWidth(1120);
        primaryStage.setMinHeight(680);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    @Override
    public void stop() {
        ControllerRegistry.runShutdownHook();
    }
}
