package com.studyos.bl.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class CalendarEntry {
    private final String entryId;
    private final CalendarEntryType sourceType;
    private final Integer subjectId;
    private final String title;
    private final String description;
    private final LocalDateTime dateTime;
    private final boolean completed;
    private final String submissionUrl;
    private final String courseName;

    public CalendarEntry(String entryId,
                         CalendarEntryType sourceType,
                         Integer subjectId,
                         String title,
                         String description,
                         LocalDateTime dateTime,
                         boolean completed,
                         String submissionUrl,
                         String courseName) {
        this.entryId = entryId;
        this.sourceType = sourceType;
        this.subjectId = subjectId;
        this.title = title;
        this.description = description;
        this.dateTime = dateTime;
        this.completed = completed;
        this.submissionUrl = submissionUrl;
        this.courseName = courseName;
    }

    public String getEntryId() {
        return entryId;
    }

    public CalendarEntryType getSourceType() {
        return sourceType;
    }

    public Integer getSubjectId() {
        return subjectId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public LocalDate getDate() {
        return dateTime != null ? dateTime.toLocalDate() : null;
    }

    public boolean isCompleted() {
        return completed;
    }

    public String getSubmissionUrl() {
        return submissionUrl;
    }

    public String getCourseName() {
        return courseName;
    }
}
