package com.studyos.bl.controller;

import com.studyos.bl.model.GoogleAuthToken;

public interface SubjectChangeListener {

    void onAcademicDataChanged();

    default void onDatabaseStatusChanged(String statusBadge, boolean healthy) {
    }

    default void onGoogleAccountStatusChanged(GoogleAuthToken token) {
    }
}
