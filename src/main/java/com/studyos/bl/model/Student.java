package com.studyos.bl.model;

public class Student extends AcademicPerson {
    private String rollNumber;
    private String semester;

    public Student() {
    }

    public Student(int studentId, String name, String academicEmail, String semester) {
        super(studentId, name, academicEmail, "Computer Science", "Campus Study Commons", "Flexible");
        this.rollNumber = "";
        this.semester = semester;
    }

    public Student(int personId,
                   String name,
                   String email,
                   String department,
                   String rollNumber,
                   String semester) {
        super(personId, name, email, department, "Campus Study Commons", "By Peer Schedule");
        this.rollNumber = rollNumber;
        this.semester = semester;
    }

    @Override
    public String getRoleCategory() {
        return "Student";
    }

    @Override
    public String getLocationSummary() {
        return (department != null ? department : "Computer Science")
                + (semester != null && !semester.isBlank() ? " • " + semester : "");
    }

    @Override
    public String getContactCardText() {
        return String.format(
                "%s (%s)%nSemester: %s%nDepartment: %s%nAcademic Email: %s",
                name,
                rollNumber != null && !rollNumber.isBlank() ? rollNumber : "Undergraduate",
                semester != null ? semester : "",
                department != null ? department : "Computer Science",
                getAcademicEmail()
        );
    }

    public int getStudentId() {
        return personId;
    }

    public void setStudentId(int studentId) {
        this.personId = studentId;
    }

    public String getAcademicEmail() {
        return getEmail();
    }

    public void setAcademicEmail(String academicEmail) {
        setEmail(academicEmail);
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public void setRollNumber(String rollNumber) {
        this.rollNumber = rollNumber;
    }

    public String getSemester() {
        return semester;
    }

    public void setSemester(String semester) {
        this.semester = semester;
    }
}
