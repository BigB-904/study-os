package com.studyos.bl.model;

import com.studyos.bl.interfaces.IOSLauncherService;

import java.io.IOException;
import java.net.URI;

public class UrlAction extends WorkspaceAction {

    public UrlAction() {
    }

    public UrlAction(int actionId, String targetPathOrUrl, int sequenceOrder) {
        super(actionId, targetPathOrUrl, sequenceOrder);
    }

    @Override
    public boolean validateTarget() {
        if (targetPathOrUrl == null || targetPathOrUrl.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(targetPathOrUrl.trim());
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public void execute(IOSLauncherService launcher) throws IOException {
        launcher.browseUrl(targetPathOrUrl);
    }

    @Override
    public String getActionType() {
        return "URL";
    }
}
