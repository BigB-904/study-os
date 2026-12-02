package com.studyos.bl.model;

import com.studyos.bl.interfaces.IOSLauncherService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

public class DirectoryAction extends WorkspaceAction {

    public DirectoryAction() {
    }

    public DirectoryAction(int actionId, String targetPathOrUrl, int sequenceOrder) {
        super(actionId, targetPathOrUrl, sequenceOrder);
    }

    @Override
    public boolean validateTarget() {
        if (targetPathOrUrl == null || targetPathOrUrl.isBlank()) {
            return false;
        }
        try {
            Path path = Paths.get(targetPathOrUrl.trim());
            return Files.exists(path) && Files.isDirectory(path);
        } catch (InvalidPathException | SecurityException ex) {
            return false;
        }
    }

    @Override
    public void execute(IOSLauncherService launcher) throws IOException {
        launcher.openDirectory(targetPathOrUrl);
    }

    @Override
    public String getActionType() {
        return "DIRECTORY";
    }
}
