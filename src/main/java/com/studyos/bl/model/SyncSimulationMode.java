package com.studyos.bl.model;

public enum SyncSimulationMode {
    NORMAL("Normal Online Sync"),
    HTTP_429_RATE_LIMIT("Simulate HTTP 429 Retry Backoff"),
    OFFLINE_ERROR("Simulate Network Offline Error");

    private final String displayName;

    SyncSimulationMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
