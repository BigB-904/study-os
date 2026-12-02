package com.studyos.bl.model;

import java.time.LocalDate;

public class StudyTask {
    private int taskId;
    private Integer subjectId;
    private String description;
    private TaskPriority priority;
    private LocalDate dueDate;
    private TaskStatus status;

    public StudyTask() {
        this.priority = TaskPriority.MEDIUM;
        this.status = TaskStatus.PENDING;
        this.dueDate = LocalDate.now();
    }

    public StudyTask(int taskId, Integer subjectId, String description, TaskPriority priority, LocalDate dueDate, TaskStatus status) {
        this.taskId = taskId;
        this.subjectId = subjectId;
        this.description = description;
        this.priority = priority != null ? priority : TaskPriority.MEDIUM;
        this.dueDate = dueDate;
        this.status = status != null ? status : TaskStatus.PENDING;
    }

    public void markCompleted() {
        this.status = TaskStatus.COMPLETED;
    }

    public void markPending() {
        if (dueDate != null && dueDate.isBefore(LocalDate.now())) {
            this.status = TaskStatus.OVERDUE;
        } else {
            this.status = TaskStatus.PENDING;
        }
    }

    public boolean isOverdue() {
        if (status == TaskStatus.COMPLETED) {
            return false;
        }
        return status == TaskStatus.OVERDUE || (dueDate != null && dueDate.isBefore(LocalDate.now()));
    }

    public int getTaskId() {
        return taskId;
    }

    public void setTaskId(int taskId) {
        this.taskId = taskId;
    }

    public Integer getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Integer subjectId) {
        this.subjectId = subjectId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }
}
