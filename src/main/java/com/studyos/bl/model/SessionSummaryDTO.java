package com.studyos.bl.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SessionSummaryDTO {
    private int totalSessionsCount;
    private long totalFocusMinutes;
    private double averageProductivityScore;
    private int completedTasksCount;
    private int pendingTasksCount;
    private int overdueTasksCount;
    private StudySession focusedSession;
    private Map<String, Integer> completedTasksBySubject = new LinkedHashMap<>();
    private Map<String, Integer> totalTasksBySubject = new LinkedHashMap<>();
    private List<String> urgentDeadlines48h = new ArrayList<>();

    public SessionSummaryDTO() {
    }

    public int getTotalSessionsCount() {
        return totalSessionsCount;
    }

    public void setTotalSessionsCount(int totalSessionsCount) {
        this.totalSessionsCount = totalSessionsCount;
    }

    public long getTotalFocusMinutes() {
        return totalFocusMinutes;
    }

    public void setTotalFocusMinutes(long totalFocusMinutes) {
        this.totalFocusMinutes = totalFocusMinutes;
    }

    public double getAverageProductivityScore() {
        return averageProductivityScore;
    }

    public void setAverageProductivityScore(double averageProductivityScore) {
        this.averageProductivityScore = averageProductivityScore;
    }

    public int getCompletedTasksCount() {
        return completedTasksCount;
    }

    public void setCompletedTasksCount(int completedTasksCount) {
        this.completedTasksCount = completedTasksCount;
    }

    public int getPendingTasksCount() {
        return pendingTasksCount;
    }

    public void setPendingTasksCount(int pendingTasksCount) {
        this.pendingTasksCount = pendingTasksCount;
    }

    public int getOverdueTasksCount() {
        return overdueTasksCount;
    }

    public void setOverdueTasksCount(int overdueTasksCount) {
        this.overdueTasksCount = overdueTasksCount;
    }

    public StudySession getFocusedSession() {
        return focusedSession;
    }

    public void setFocusedSession(StudySession focusedSession) {
        this.focusedSession = focusedSession;
    }

    public Map<String, Integer> getCompletedTasksBySubject() {
        return completedTasksBySubject;
    }

    public void setCompletedTasksBySubject(Map<String, Integer> completedTasksBySubject) {
        this.completedTasksBySubject = completedTasksBySubject != null ? completedTasksBySubject : new LinkedHashMap<>();
    }

    public Map<String, Integer> getTotalTasksBySubject() {
        return totalTasksBySubject;
    }

    public void setTotalTasksBySubject(Map<String, Integer> totalTasksBySubject) {
        this.totalTasksBySubject = totalTasksBySubject != null ? totalTasksBySubject : new LinkedHashMap<>();
    }

    public List<String> getUrgentDeadlines48h() {
        return urgentDeadlines48h;
    }

    public void setUrgentDeadlines48h(List<String> urgentDeadlines48h) {
        this.urgentDeadlines48h = urgentDeadlines48h != null ? urgentDeadlines48h : new ArrayList<>();
    }
}
