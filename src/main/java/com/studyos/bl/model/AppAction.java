package com.studyos.bl.model;

import com.studyos.bl.interfaces.IOSLauncherService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

public class AppAction extends WorkspaceAction {
    private String launchArguments;

    public AppAction() {
    }

    public AppAction(int actionId, String targetPathOrUrl, int sequenceOrder, String launchArguments) {
        super(actionId, targetPathOrUrl, sequenceOrder);
        this.launchArguments = launchArguments;
    }

    @Override
    public boolean validateTarget() {
        if (targetPathOrUrl == null || targetPathOrUrl.isBlank()) {
            return false;
        }
        try {
            Path path = Paths.get(targetPathOrUrl.trim());
            return Files.exists(path) && Files.isRegularFile(path);
        } catch (InvalidPathException | SecurityException ex) {
            return false;
        }
    }

    @Override
    public void execute(IOSLauncherService launcher) throws IOException {
        launcher.launchExecutable(targetPathOrUrl, launchArguments);
    }

    @Override
    public String getActionType() {
        return "APP";
    }

    public String getLaunchArguments() {
        return launchArguments;
    }

    public void setLaunchArguments(String launchArguments) {
        this.launchArguments = launchArguments;
    }
}
