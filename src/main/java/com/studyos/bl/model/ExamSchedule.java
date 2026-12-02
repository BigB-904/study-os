package com.studyos.bl.model;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ExamSchedule {
    private int examId;
    private int subjectId;
    private String examType;
    private LocalDateTime examDateTime;
    private String syllabusScope;
    private boolean completed;

    public ExamSchedule() {
    }

    public ExamSchedule(int examId, int subjectId, String examType, LocalDateTime examDateTime, String syllabusScope, boolean completed) {
        this.examId = examId;
        this.subjectId = subjectId;
        this.examType = examType;
        this.examDateTime = examDateTime;
        this.syllabusScope = syllabusScope;
        this.completed = completed;
    }

    public boolean isFutureDate() {
        return examDateTime != null && examDateTime.isAfter(LocalDateTime.now());
    }

    public Duration computeRemainingDuration() {
        if (examDateTime == null || completed) {
            return Duration.ZERO;
        }
        Duration diff = Duration.between(LocalDateTime.now(), examDateTime);
        return diff.isNegative() ? Duration.ZERO : diff;
    }

    public UrgencyLevel determineUrgencyLevel() {
        if (examDateTime == null) {
            return UrgencyLevel.GREEN;
        }
        Duration raw = Duration.between(LocalDateTime.now(), examDateTime);
        if (!raw.isPositive() || examDateTime.toLocalDate().isEqual(LocalDate.now())) {
            return UrgencyLevel.TODAY;
        }
        double daysRemaining = raw.toMinutes() / (60.0 * 24.0);
        if (daysRemaining > 14.0) {
            return UrgencyLevel.GREEN;
        }
        if (daysRemaining >= 7.0) {
            return UrgencyLevel.ORANGE;
        }
        return UrgencyLevel.RED;
    }

    public String formatRemainingCountdown() {
        if (completed) {
            return "Completed";
        }
        Duration remaining = computeRemainingDuration();
        if (remaining.isZero()) {
            return "0d 0h 0m (Due Now)";
        }
        long days = remaining.toDays();
        long hours = remaining.toHoursPart();
        long minutes = remaining.toMinutesPart();
        return String.format("%dd %02dh %02dm", days, hours, minutes);
    }

    public int getExamId() {
        return examId;
    }

    public void setExamId(int examId) {
        this.examId = examId;
    }

    public int getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(int subjectId) {
        this.subjectId = subjectId;
    }

    public String getExamType() {
        return examType;
    }

    public void setExamType(String examType) {
        this.examType = examType;
    }

    public LocalDateTime getExamDateTime() {
        return examDateTime;
    }

    public void setExamDateTime(LocalDateTime examDateTime) {
        this.examDateTime = examDateTime;
    }

    public String getSyllabusScope() {
        return syllabusScope;
    }

    public void setSyllabusScope(String syllabusScope) {
        this.syllabusScope = syllabusScope;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }
}
