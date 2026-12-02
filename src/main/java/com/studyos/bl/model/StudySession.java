package com.studyos.bl.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class StudySession {
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int sessionId;
    private Integer workspaceId;
    private LocalDateTime sessionStart;
    private LocalDateTime sessionEnd;
    private long durationMinutes;
    private int completedTasks;
    private double productivityScore;
    private String notes;

    public StudySession() {
    }

    public StudySession(int sessionId,
                        Integer workspaceId,
                        LocalDateTime sessionStart,
                        LocalDateTime sessionEnd,
                        long durationMinutes,
                        int completedTasks,
                        double productivityScore,
                        String notes) {
        this.sessionId = sessionId;
        this.workspaceId = workspaceId;
        this.sessionStart = sessionStart;
        this.sessionEnd = sessionEnd;
        this.durationMinutes = durationMinutes;
        this.completedTasks = completedTasks;
        this.productivityScore = productivityScore;
        this.notes = notes;
    }

    public void startTimer() {
        this.sessionStart = LocalDateTime.now();
        this.sessionEnd = null;
    }

    public void stopTimer() {
        this.sessionEnd = LocalDateTime.now();
        if (this.sessionStart == null) {
            this.sessionStart = this.sessionEnd;
            this.durationMinutes = 0;
            return;
        }
        Duration elapsed = Duration.between(this.sessionStart, this.sessionEnd);
        if (elapsed.getSeconds() <= 0) {
            this.durationMinutes = 0;
        } else {
            this.durationMinutes = Math.max(1L, elapsed.toMinutes());
        }
    }

    public double calculateProductivityScore() {
        double durationPoints = Math.min(60.0, (durationMinutes / 60.0) * 60.0);
        double taskPoints = Math.min(40.0, completedTasks * 10.0);
        double raw = Math.min(100.0, durationPoints + taskPoints);
        this.productivityScore = Math.round(raw * 10.0) / 10.0;
        return this.productivityScore;
    }

    public String toMarkdownSummary() {
        return toMarkdownSummary(null);
    }

    public String toMarkdownSummary(SessionSummaryDTO metrics) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Study OS — Session & Daily Activity Summary\n\n");
        sb.append("## Current Session Overview\n");
        sb.append("- **Session Start:** ")
                .append(sessionStart != null ? sessionStart.format(TS_FMT) : "N/A").append("\n");
        sb.append("- **Session End:** ")
                .append(sessionEnd != null ? sessionEnd.format(TS_FMT) : "N/A").append("\n");
        sb.append("- **Focus Duration:** ").append(durationMinutes).append(" minutes\n");
        sb.append("- **Completed Tasks:** ").append(completedTasks).append("\n");
        sb.append("- **Productivity Score:** ").append(String.format("%.1f / 100.0", productivityScore)).append("\n");
        if (notes != null && !notes.isBlank()) {
            sb.append("- **Session Notes:** ").append(notes.trim()).append("\n");
        }

        if (metrics != null) {
            sb.append("\n## SQL Aggregated Cumulative Metrics\n");
            sb.append("- **Total Recorded Sessions:** ").append(metrics.getTotalSessionsCount()).append("\n");
            sb.append("- **Cumulative Focus Time:** ").append(metrics.getTotalFocusMinutes()).append(" minutes\n");
            sb.append("- **Average Productivity Score:** ")
                    .append(String.format("%.1f%%", metrics.getAverageProductivityScore())).append("\n");
            sb.append("- **Task Breakdown:** ")
                    .append(metrics.getCompletedTasksCount()).append(" Completed | ")
                    .append(metrics.getPendingTasksCount()).append(" Pending | ")
                    .append(metrics.getOverdueTasksCount()).append(" Overdue\n");

            if (!metrics.getCompletedTasksBySubject().isEmpty()) {
                sb.append("\n## Completed Tasks by Subject\n");
                for (Map.Entry<String, Integer> entry : metrics.getCompletedTasksBySubject().entrySet()) {
                    sb.append("- **").append(entry.getKey()).append(":** ")
                            .append(entry.getValue()).append(" completed\n");
                }
            }

            sb.append("\n## Urgent 48-Hour Deadline Alerts\n");
            if (metrics.getUrgentDeadlines48h().isEmpty()) {
                sb.append("- No critical deadlines due within the next 48 hours.\n");
            } else {
                for (String alert : metrics.getUrgentDeadlines48h()) {
                    sb.append("- [!] ").append(alert).append("\n");
                }
            }
        }
        return sb.toString();
    }

    public int getSessionId() {
        return sessionId;
    }

    public void setSessionId(int sessionId) {
        this.sessionId = sessionId;
    }

    public Integer getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(Integer workspaceId) {
        this.workspaceId = workspaceId;
    }

    public LocalDateTime getSessionStart() {
        return sessionStart;
    }

    public void setSessionStart(LocalDateTime sessionStart) {
        this.sessionStart = sessionStart;
    }

    public LocalDateTime getSessionEnd() {
        return sessionEnd;
    }

    public void setSessionEnd(LocalDateTime sessionEnd) {
        this.sessionEnd = sessionEnd;
    }

    public long getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(long durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(int completedTasks) {
        this.completedTasks = completedTasks;
    }

    public double getProductivityScore() {
        return productivityScore;
    }

    public void setProductivityScore(double productivityScore) {
        this.productivityScore = productivityScore;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
