package com.studyos.bl.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SyncSummaryDTO {
    private boolean success;
    private int coursesScanned;
    private int totalFetched;
    private int insertedCount;
    private int updatedCount;
    private LocalDateTime syncedAt;
    private String statusMessage;
    private List<String> activityLog = new ArrayList<>();

    public SyncSummaryDTO() {
        this.syncedAt = LocalDateTime.now();
    }

    public SyncSummaryDTO(boolean success,
                          int coursesScanned,
                          int totalFetched,
                          int insertedCount,
                          int updatedCount,
                          String statusMessage,
                          List<String> activityLog) {
        this.success = success;
        this.coursesScanned = coursesScanned;
        this.totalFetched = totalFetched;
        this.insertedCount = insertedCount;
        this.updatedCount = updatedCount;
        this.syncedAt = LocalDateTime.now();
        this.statusMessage = statusMessage;
        this.activityLog = activityLog != null ? activityLog : new ArrayList<>();
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public int getCoursesScanned() {
        return coursesScanned;
    }

    public void setCoursesScanned(int coursesScanned) {
        this.coursesScanned = coursesScanned;
    }

    public int getTotalFetched() {
        return totalFetched;
    }

    public void setTotalFetched(int totalFetched) {
        this.totalFetched = totalFetched;
    }

    public int getInsertedCount() {
        return insertedCount;
    }

    public void setInsertedCount(int insertedCount) {
        this.insertedCount = insertedCount;
    }

    public int getUpdatedCount() {
        return updatedCount;
    }

    public void setUpdatedCount(int updatedCount) {
        this.updatedCount = updatedCount;
    }

    public LocalDateTime getSyncedAt() {
        return syncedAt;
    }

    public void setSyncedAt(LocalDateTime syncedAt) {
        this.syncedAt = syncedAt;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public void setStatusMessage(String statusMessage) {
        this.statusMessage = statusMessage;
    }

    public List<String> getActivityLog() {
        return activityLog;
    }

    public void setActivityLog(List<String> activityLog) {
        this.activityLog = activityLog != null ? activityLog : new ArrayList<>();
    }
}
