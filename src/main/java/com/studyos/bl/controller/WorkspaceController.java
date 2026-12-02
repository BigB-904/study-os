package com.studyos.bl.controller;

import com.studyos.bl.interfaces.IOSLauncherService;
import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.model.SessionSummaryDTO;
import com.studyos.bl.model.StudySession;
import com.studyos.bl.model.WorkspaceAction;
import com.studyos.bl.model.WorkspaceProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;

public class WorkspaceController {
    private final IStudyRepository repository;
    private final IOSLauncherService launcherService;
    private final StudyEventBus eventBus;

    private StudySession activeSession;
    private int sessionCompletedTaskCounter;

    public WorkspaceController(IStudyRepository repository, IOSLauncherService launcherService, StudyEventBus eventBus) {
        this.repository = repository;
        this.launcherService = launcherService;
        this.eventBus = eventBus;
    }

    public List<WorkspaceProfile> getAllWorkspaces() {
        return repository.findAllWorkspaces();
    }

    public WorkspaceProfile getWorkspaceById(int workspaceId) {
        return repository.findWorkspaceById(workspaceId);
    }

    public WorkspaceProfile saveWorkspace(WorkspaceProfile workspace) {
        if (workspace == null) {
            throw new IllegalArgumentException("Workspace profile cannot be null.");
        }
        if (workspace.getWorkspaceName() == null || workspace.getWorkspaceName().isBlank()) {
            throw new IllegalArgumentException("Workspace name cannot be blank.");
        }
        if (workspace.getActions() == null || workspace.getActions().isEmpty()) {
            throw new IllegalArgumentException("Cannot save workspace with zero actions. Add at least one App, Folder, or URL.");
        }
        for (WorkspaceAction action : workspace.getActions()) {
            if (!action.validateTarget()) {
                throw new IllegalArgumentException("Invalid target in " + action.getActionType()
                        + " action: " + action.getTargetPathOrUrl());
            }
        }
        WorkspaceProfile saved = repository.saveWorkspace(workspace);
        eventBus.notifyAcademicDataChanged();
        return saved;
    }

    public void deleteWorkspace(int workspaceId) {
        repository.deleteWorkspace(workspaceId);
        eventBus.notifyAcademicDataChanged();
    }

    public List<String> launchWorkspace(WorkspaceProfile workspace) {
        if (workspace == null) {
            throw new IllegalArgumentException("Select a workspace profile to launch.");
        }
        WorkspaceProfile hydrated = workspace.getActions().isEmpty() && workspace.getWorkspaceId() > 0
                ? repository.findWorkspaceById(workspace.getWorkspaceId())
                : workspace;
        if (hydrated == null || hydrated.getActions().isEmpty()) {
            throw new IllegalArgumentException("Workspace contains no launchable actions.");
        }

        if (activeSession == null) {
            activeSession = new StudySession();
            activeSession.setWorkspaceId(hydrated.getWorkspaceId());
            activeSession.startTimer();
            sessionCompletedTaskCounter = 0;
        } else if (activeSession.getWorkspaceId() == null) {
            activeSession.setWorkspaceId(hydrated.getWorkspaceId());
        }

        return hydrated.executeAllActions(launcherService);
    }

    public void launchSingleActionAsync(WorkspaceAction action, Consumer<String> onError) {
        if (action == null) {
            return;
        }
        Thread runner = new Thread(() -> {
            try {
                action.execute(launcherService);
            } catch (IOException | RuntimeException ex) {
                if (onError != null) {
                    onError.accept(action.getActionType() + " [" + action.getTargetPathOrUrl() + "]: " + ex.getMessage());
                }
            }
        }, "StudyOS-SingleActionTest");
        runner.setDaemon(true);
        runner.start();
    }

    public StudySession startManualFocusSession() {
        if (activeSession == null) {
            activeSession = new StudySession();
            activeSession.startTimer();
            sessionCompletedTaskCounter = 0;
        }
        return activeSession;
    }

    public void incrementSessionCompletedTasks() {
        if (activeSession != null) {
            sessionCompletedTaskCounter++;
        }
    }

    public boolean hasActiveSession() {
        return activeSession != null && activeSession.getSessionStart() != null;
    }

    public StudySession getActiveSession() {
        return activeSession;
    }

    public Duration getActiveSessionElapsed() {
        if (!hasActiveSession()) {
            return Duration.ZERO;
        }
        Duration diff = Duration.between(activeSession.getSessionStart(), LocalDateTime.now());
        return diff.isNegative() ? Duration.ZERO : diff;
    }

    public SessionSummaryDTO endActiveSessionAndSave(String notes) {
        StudySession sessionToSave = activeSession;
        if (sessionToSave == null) {
            sessionToSave = new StudySession();
            sessionToSave.setSessionStart(LocalDateTime.now().minusMinutes(1));
        }
        sessionToSave.stopTimer();
        SessionSummaryDTO baseline = repository.getSessionActivityMetrics(0);
        int tasksDone = sessionCompletedTaskCounter > 0
                ? sessionCompletedTaskCounter
                : baseline.getCompletedTasksCount();
        sessionToSave.setCompletedTasks(tasksDone);
        sessionToSave.setNotes(notes != null ? notes.trim() : "");
        sessionToSave.calculateProductivityScore();

        StudySession persisted = repository.saveSession(sessionToSave);
        activeSession = null;
        sessionCompletedTaskCounter = 0;
        eventBus.notifyAcademicDataChanged();

        SessionSummaryDTO updatedMetrics = repository.getSessionActivityMetrics(persisted.getSessionId());
        updatedMetrics.setFocusedSession(persisted);
        return updatedMetrics;
    }

    public SessionSummaryDTO buildCurrentSummaryPreview() {
        SessionSummaryDTO metrics = repository.getSessionActivityMetrics(0);
        if (activeSession != null) {
            StudySession preview = new StudySession();
            preview.setWorkspaceId(activeSession.getWorkspaceId());
            preview.setSessionStart(activeSession.getSessionStart());
            preview.stopTimer();
            preview.setCompletedTasks(sessionCompletedTaskCounter > 0
                    ? sessionCompletedTaskCounter
                    : metrics.getCompletedTasksCount());
            preview.setNotes("Active focus session in progress");
            preview.calculateProductivityScore();
            metrics.setFocusedSession(preview);
        } else {
            StudySession dailySnapshot = new StudySession(
                    0,
                    null,
                    LocalDateTime.now().minusMinutes(Math.max(1, metrics.getTotalFocusMinutes())),
                    LocalDateTime.now(),
                    metrics.getTotalFocusMinutes(),
                    metrics.getCompletedTasksCount(),
                    metrics.getAverageProductivityScore(),
                    "Cumulative Study OS Activity Snapshot"
            );
            metrics.setFocusedSession(dailySnapshot);
        }
        return metrics;
    }

    public void exportMarkdownSummary(SessionSummaryDTO summary, Path outputFile) throws IOException {
        StudySession target = summary.getFocusedSession() != null
                ? summary.getFocusedSession()
                : new StudySession();
        String markdown = target.toMarkdownSummary(summary);
        Files.writeString(outputFile, markdown, StandardCharsets.UTF_8);
    }
}
