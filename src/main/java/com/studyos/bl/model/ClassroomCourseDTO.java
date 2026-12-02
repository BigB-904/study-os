package com.studyos.bl.model;

public class ClassroomCourseDTO {
    private final String courseId;
    private final String courseCode;
    private final String courseName;
    private final String section;

    public ClassroomCourseDTO(String courseId, String courseCode, String courseName, String section) {
        this.courseId = courseId;
        this.courseCode = courseCode;
        this.courseName = courseName;
        this.section = section;
    }

    public String getCourseId() {
        return courseId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public String getSection() {
        return section;
    }
}
