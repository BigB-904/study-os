package com.studyos.bl.controller;

import com.studyos.bl.model.GoogleAuthToken;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public class StudyEventBus {
    private final List<SubjectChangeListener> listeners = new CopyOnWriteArrayList<>();
    private volatile Consumer<Runnable> uiThreadDispatcher;

    public StudyEventBus() {
        this(Runnable::run);
    }

    public StudyEventBus(Consumer<Runnable> uiThreadDispatcher) {
        this.uiThreadDispatcher = uiThreadDispatcher != null ? uiThreadDispatcher : Runnable::run;
    }

    public void setUiThreadDispatcher(Consumer<Runnable> uiThreadDispatcher) {
        this.uiThreadDispatcher = uiThreadDispatcher != null ? uiThreadDispatcher : Runnable::run;
    }

    public void register(SubjectChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void unregister(SubjectChangeListener listener) {
        listeners.remove(listener);
    }

    public void notifyAcademicDataChanged() {
        dispatch(() -> {
            for (SubjectChangeListener listener : listeners) {
                listener.onAcademicDataChanged();
            }
        });
    }

    public void notifyDatabaseStatusChanged(String statusBadge, boolean healthy) {
        dispatch(() -> {
            for (SubjectChangeListener listener : listeners) {
                listener.onDatabaseStatusChanged(statusBadge, healthy);
            }
        });
    }

    public void notifyGoogleAccountStatusChanged(GoogleAuthToken token) {
        dispatch(() -> {
            for (SubjectChangeListener listener : listeners) {
                listener.onGoogleAccountStatusChanged(token);
            }
        });
    }

    private void dispatch(Runnable action) {
        uiThreadDispatcher.accept(action);
    }
}
