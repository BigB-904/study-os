package com.studyos.bl.model;

import com.studyos.bl.interfaces.IOSLauncherService;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class WorkspaceProfile {
    private int workspaceId;
    private Integer subjectId;
    private String workspaceName;
    private LocalDateTime createdAt;
    private List<WorkspaceAction> actions = new ArrayList<>();

    public WorkspaceProfile() {
        this.createdAt = LocalDateTime.now();
    }

    public WorkspaceProfile(int workspaceId, Integer subjectId, String workspaceName, LocalDateTime createdAt) {
        this.workspaceId = workspaceId;
        this.subjectId = subjectId;
        this.workspaceName = workspaceName;
        this.createdAt = createdAt != null ? createdAt : LocalDateTime.now();
    }

    public WorkspaceAction createAction(String type, String target, String args) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Action type is required.");
        }
        int nextSeq = actions.size() + 1;
        WorkspaceAction created = switch (type.trim().toUpperCase()) {
            case "APP" -> new AppAction(0, target, nextSeq, args);
            case "DIRECTORY", "FOLDER" -> new DirectoryAction(0, target, nextSeq);
            case "URL" -> new UrlAction(0, target, nextSeq);
            default -> throw new IllegalArgumentException("Unsupported workspace action type: " + type);
        };
        actions.add(created);
        return created;
    }

    public List<String> executeAllActions(IOSLauncherService launcher) {
        List<String> errors = new ArrayList<>();
        if (actions == null || actions.isEmpty()) {
            return errors;
        }
        List<WorkspaceAction> ordered = new ArrayList<>(actions);
        ordered.sort(Comparator.comparingInt(WorkspaceAction::getSequenceOrder));

        ExecutorService pool = Executors.newFixedThreadPool(Math.min(ordered.size(), 6));
        try {
            List<Callable<String>> callables = new ArrayList<>();
            for (WorkspaceAction action : ordered) {
                callables.add(() -> {
                    try {
                        action.execute(launcher);
                        return null;
                    } catch (IOException | RuntimeException ex) {
                        return action.getActionType() + " [" + action.getTargetPathOrUrl() + "]: " + ex.getMessage();
                    }
                });
            }
            List<Future<String>> futures = pool.invokeAll(callables, 15, TimeUnit.SECONDS);
            for (int i = 0; i < futures.size(); i++) {
                Future<String> future = futures.get(i);
                try {
                    if (future.isCancelled()) {
                        errors.add(ordered.get(i).getTargetPathOrUrl() + ": Launch timed out.");
                    } else {
                        String err = future.get();
                        if (err != null) {
                            errors.add(err);
                        }
                    }
                } catch (Exception ex) {
                    errors.add(ordered.get(i).getTargetPathOrUrl() + ": " + ex.getMessage());
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            errors.add("Workspace execution interrupted.");
        } finally {
            pool.shutdownNow();
        }
        return errors;
    }

    public int getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(int workspaceId) {
        this.workspaceId = workspaceId;
    }

    public Integer getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Integer subjectId) {
        this.subjectId = subjectId;
    }

    public String getWorkspaceName() {
        return workspaceName;
    }

    public void setWorkspaceName(String workspaceName) {
        this.workspaceName = workspaceName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<WorkspaceAction> getActions() {
        return actions;
    }

    public void setActions(List<WorkspaceAction> actions) {
        this.actions = actions != null ? actions : new ArrayList<>();
    }
}
