package com.studyos.bl.model;

import java.time.LocalDateTime;

public class ClassroomAssignment {
    private String assignmentId;
    private Integer subjectId;
    private String courseName;
    private String title;
    private String description;
    private LocalDateTime dueDate;
    private String submissionUrl;

    public ClassroomAssignment() {
    }

    public ClassroomAssignment(String assignmentId,
                               Integer subjectId,
                               String courseName,
                               String title,
                               String description,
                               LocalDateTime dueDate,
                               String submissionUrl) {
        this.assignmentId = assignmentId;
        this.subjectId = subjectId;
        this.courseName = courseName;
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.submissionUrl = submissionUrl;
    }

    public String getAssignmentId() {
        return assignmentId;
    }

    public void setAssignmentId(String assignmentId) {
        this.assignmentId = assignmentId;
    }

    public Integer getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Integer subjectId) {
        this.subjectId = subjectId;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDateTime dueDate) {
        this.dueDate = dueDate;
    }

    public String getSubmissionUrl() {
        return submissionUrl;
    }

    public void setSubmissionUrl(String submissionUrl) {
        this.submissionUrl = submissionUrl;
    }
}
