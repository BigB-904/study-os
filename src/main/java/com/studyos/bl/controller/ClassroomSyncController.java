package com.studyos.bl.controller;

import com.studyos.bl.interfaces.IClassroomSyncAdapter;
import com.studyos.bl.interfaces.IStudyRepository;
import com.studyos.bl.interfaces.ITokenEncryptionService;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.ClassroomCourseDTO;
import com.studyos.bl.model.GoogleAuthToken;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SyncSimulationMode;
import com.studyos.bl.model.SyncSummaryDTO;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class ClassroomSyncController {
    private static final int MAX_RETRIES = 3;

    private final IStudyRepository repository;
    private final IClassroomSyncAdapter syncAdapter;
    private final ITokenEncryptionService encryptionService;
    private final StudyEventBus eventBus;

    private GoogleAuthToken connectedToken;

    public ClassroomSyncController(IStudyRepository repository,
                                   IClassroomSyncAdapter syncAdapter,
                                   ITokenEncryptionService encryptionService,
                                   StudyEventBus eventBus) {
        this.repository = repository;
        this.syncAdapter = syncAdapter;
        this.encryptionService = encryptionService;
        this.eventBus = eventBus;
        this.connectedToken = encryptionService.loadGoogleToken();
    }

    public String buildGoogleConsentUrl() {
        return syncAdapter.buildAuthUrl("http://127.0.0.1:8888/Callback");
    }

    public GoogleAuthToken authorizeGoogleAccount(String authorizationCode) throws IOException {
        GoogleAuthToken rawToken = syncAdapter.exchangeAuthCode(authorizationCode);
        String encryptedRefresh = encryptionService.encrypt(rawToken.getEncryptedRefreshToken());
        rawToken.setEncryptedRefreshToken(encryptedRefresh);
        encryptionService.saveGoogleToken(rawToken);
        this.connectedToken = rawToken;
        eventBus.notifyGoogleAccountStatusChanged(rawToken);
        return rawToken;
    }

    public void disconnectGoogleAccount() {
        this.connectedToken = null;
        encryptionService.clearGoogleToken();
        eventBus.notifyGoogleAccountStatusChanged(null);
    }

    public boolean isGoogleConnected() {
        return connectedToken != null && connectedToken.isValid();
    }

    public GoogleAuthToken getConnectedToken() {
        return connectedToken;
    }

    public SyncSimulationMode getSyncSimulationMode() {
        return syncAdapter.getSimulationMode();
    }

    public void setSyncSimulationMode(SyncSimulationMode mode) {
        syncAdapter.setSimulationMode(mode);
    }

    public SyncSummaryDTO synchronizeClassroom(Consumer<String> statusUpdater) {
        List<String> logs = new ArrayList<>();
        GoogleAuthToken token = getConnectedToken();
        if (token == null || !token.isValid()) {
            return new SyncSummaryDTO(false, 0, 0, 0, 0,
                    "Google account is not connected. Connect your account in Settings first.", logs);
        }

        List<ClassroomCourseDTO> courses = null;
        long backoffMs = 600L;

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                publishStatus(statusUpdater, "Connecting to Google Classroom (Attempt " + attempt + "/" + MAX_RETRIES + ")...");
                courses = syncAdapter.fetchActiveCourses(token);
                logs.add("Attempt " + attempt + ": Connected to Google Classroom (" + courses.size() + " active courses found).");
                break;
            } catch (IOException ex) {
                String msg = ex.getMessage() != null ? ex.getMessage() : "Unknown sync error";
                logs.add("Attempt " + attempt + " failed: " + msg);
                if (msg.contains("429") && attempt < MAX_RETRIES) {
                    publishStatus(statusUpdater, "Rate limit reached. Retrying in " + backoffMs + " ms...");
                    logs.add("Exponential backoff sleep: " + backoffMs + " ms before retry #" + (attempt + 1));
                    try {
                        Thread.sleep(backoffMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return new SyncSummaryDTO(false, 0, 0, 0, 0, "Classroom sync cancelled.", logs);
                    }
                    backoffMs *= 2;
                } else {
                    return new SyncSummaryDTO(false, 0, 0, 0, 0, msg, logs);
                }
            }
        }

        if (courses == null) {
            return new SyncSummaryDTO(false, 0, 0, 0, 0, "Unable to fetch active Classroom courses.", logs);
        }
        if (courses.isEmpty()) {
            logs.add("No active enrolled Google Classroom courses detected.");
            return new SyncSummaryDTO(true, 0, 0, 0, 0,
                    "No active enrolled Google Classroom courses detected for this account.", logs);
        }

        Map<String, Integer> subjectByCourseCode = new HashMap<>();
        for (Subject s : repository.findAllSubjects()) {
            subjectByCourseCode.put(s.getCourseCode().trim().toUpperCase(), s.getSubjectId());
        }

        Set<String> existingIds = repository.findExistingAssignmentIds();
        List<ClassroomAssignment> allFetched = new ArrayList<>();
        int inserted = 0;
        int updated = 0;

        try {
            for (ClassroomCourseDTO course : courses) {
                publishStatus(statusUpdater, "Fetching coursework for " + course.getCourseCode() + " — " + course.getCourseName() + "...");
                List<ClassroomAssignment> workItems = syncAdapter.fetchCourseWork(token, course.getCourseId());
                Integer matchedSubjectId = subjectByCourseCode.get(course.getCourseCode().trim().toUpperCase());
                for (ClassroomAssignment item : workItems) {
                    item.setSubjectId(matchedSubjectId);
                    if (existingIds.contains(item.getAssignmentId())) {
                        updated++;
                    } else {
                        inserted++;
                    }
                    allFetched.add(item);
                }
                logs.add(course.getCourseCode() + ": Retrieved " + workItems.size() + " coursework item(s).");
            }
        } catch (IOException ex) {
            return new SyncSummaryDTO(false, courses.size(), allFetched.size(), 0, 0,
                    "Failed while fetching coursework: " + ex.getMessage(), logs);
        }

        repository.upsertClassroomAssignments(allFetched);
        eventBus.notifyAcademicDataChanged();

        String summaryMsg = String.format("Synchronized %d coursework items across %d courses (%d new, %d updated).",
                allFetched.size(), courses.size(), inserted, updated);
        logs.add("Coursework synchronized and saved.");
        return new SyncSummaryDTO(true, courses.size(), allFetched.size(), inserted, updated, summaryMsg, logs);
    }

    private void publishStatus(Consumer<String> statusUpdater, String text) {
        if (statusUpdater != null) {
            statusUpdater.accept(text);
        }
    }
}
