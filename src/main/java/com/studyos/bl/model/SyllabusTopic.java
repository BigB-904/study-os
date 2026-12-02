package com.studyos.bl.model;

public class SyllabusTopic {
    private int topicId;
    private int subjectId;
    private int weekNumber;
    private String topicTitle;
    private String description;
    private TopicStatus status;

    public SyllabusTopic() {
        this.status = TopicStatus.UNCOVERED;
    }

    public SyllabusTopic(int topicId, int subjectId, int weekNumber, String topicTitle, String description, TopicStatus status) {
        this.topicId = topicId;
        this.subjectId = subjectId;
        this.weekNumber = weekNumber;
        this.topicTitle = topicTitle;
        this.description = description;
        this.status = status != null ? status : TopicStatus.UNCOVERED;
    }

    public void toggleStatus(TopicStatus newStatus) {
        if (newStatus != null) {
            this.status = newStatus;
        }
    }

    public TopicStatus toggleStatus() {
        this.status = (this.status == TopicStatus.COMPLETED) ? TopicStatus.UNCOVERED : TopicStatus.COMPLETED;
        return this.status;
    }

    public int getTopicId() {
        return topicId;
    }

    public void setTopicId(int topicId) {
        this.topicId = topicId;
    }

    public int getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(int subjectId) {
        this.subjectId = subjectId;
    }

    public int getWeekNumber() {
        return weekNumber;
    }

    public void setWeekNumber(int weekNumber) {
        this.weekNumber = weekNumber;
    }

    public String getTopicTitle() {
        return topicTitle;
    }

    public void setTopicTitle(String topicTitle) {
        this.topicTitle = topicTitle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public TopicStatus getStatus() {
        return status;
    }

    public void setStatus(TopicStatus status) {
        this.status = status;
    }
}
