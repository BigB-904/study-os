package com.studyos.bl.model;

import com.studyos.bl.interfaces.IOSLauncherService;

import java.io.IOException;

public abstract class WorkspaceAction {
    protected int actionId;
    protected String targetPathOrUrl;
    protected int sequenceOrder;

    protected WorkspaceAction() {
    }

    protected WorkspaceAction(int actionId, String targetPathOrUrl, int sequenceOrder) {
        this.actionId = actionId;
        this.targetPathOrUrl = targetPathOrUrl;
        this.sequenceOrder = sequenceOrder;
    }

    public abstract boolean validateTarget();

    public abstract void execute(IOSLauncherService launcher) throws IOException;

    public abstract String getActionType();

    public int getActionId() {
        return actionId;
    }

    public void setActionId(int actionId) {
        this.actionId = actionId;
    }

    public String getTargetPathOrUrl() {
        return targetPathOrUrl;
    }

    public void setTargetPathOrUrl(String targetPathOrUrl) {
        this.targetPathOrUrl = targetPathOrUrl;
    }

    public int getSequenceOrder() {
        return sequenceOrder;
    }

    public void setSequenceOrder(int sequenceOrder) {
        this.sequenceOrder = sequenceOrder;
    }
}
