package com.studyos.bl.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Subject {
    private int subjectId;
    private String courseCode;
    private String title;
    private int creditHours;
    private String colorBadge;
    private Integer instructorId;
    private List<SyllabusTopic> syllabusTopics = new ArrayList<>();
    private List<ExamSchedule> exams = new ArrayList<>();
    private List<SubjectResource> resources = new ArrayList<>();

    public Subject() {
    }

    public Subject(int subjectId, String courseCode, String title, int creditHours, String colorBadge, Integer instructorId) {
        this.subjectId = subjectId;
        this.courseCode = courseCode;
        this.title = title;
        this.creditHours = creditHours;
        this.colorBadge = colorBadge;
        this.instructorId = instructorId;
    }

    public SyllabusTopic addTopic(int week, String title, String desc) {
        if (week < 1) {
            throw new IllegalArgumentException("Week number must be at least 1.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Topic title cannot be blank.");
        }
        SyllabusTopic topic = new SyllabusTopic(0, this.subjectId, week, title.trim(),
                desc != null ? desc.trim() : "", TopicStatus.UNCOVERED);
        this.syllabusTopics.add(topic);
        return topic;
    }

    public ExamSchedule scheduleExam(String type, LocalDateTime dt, String scope) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Exam type cannot be blank.");
        }
        ExamSchedule exam = new ExamSchedule(0, this.subjectId, type.trim(), dt,
                scope != null ? scope.trim() : "", false);
        if (!exam.isFutureDate()) {
            throw new IllegalArgumentException("Exam date and time must be in the future.");
        }
        this.exams.add(exam);
        return exam;
    }

    public double calculateOutlineProgress() {
        if (syllabusTopics == null || syllabusTopics.isEmpty()) {
            return 0.0;
        }
        long completed = syllabusTopics.stream()
                .filter(t -> t.getStatus() == TopicStatus.COMPLETED)
                .count();
        return (completed * 100.0) / syllabusTopics.size();
    }

    public double calculateOutlineProgressFraction() {
        return calculateOutlineProgress() / 100.0;
    }

    public int getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(int subjectId) {
        this.subjectId = subjectId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public void setCourseCode(String courseCode) {
        this.courseCode = courseCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getCreditHours() {
        return creditHours;
    }

    public void setCreditHours(int creditHours) {
        this.creditHours = creditHours;
    }

    public String getColorBadge() {
        return colorBadge;
    }

    public void setColorBadge(String colorBadge) {
        this.colorBadge = colorBadge;
    }

    public Integer getInstructorId() {
        return instructorId;
    }

    public void setInstructorId(Integer instructorId) {
        this.instructorId = instructorId;
    }

    public List<SyllabusTopic> getSyllabusTopics() {
        return syllabusTopics;
    }

    public void setSyllabusTopics(List<SyllabusTopic> syllabusTopics) {
        this.syllabusTopics = syllabusTopics != null ? syllabusTopics : new ArrayList<>();
    }

    public List<ExamSchedule> getExams() {
        return exams;
    }

    public void setExams(List<ExamSchedule> exams) {
        this.exams = exams != null ? exams : new ArrayList<>();
    }

    public List<SubjectResource> getResources() {
        return resources;
    }

    public void setResources(List<SubjectResource> resources) {
        this.resources = resources != null ? resources : new ArrayList<>();
    }

    @Override
    public String toString() {
        return courseCode + " — " + title;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Subject other)) return false;
        return subjectId > 0 && subjectId == other.subjectId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(subjectId);
    }
}
