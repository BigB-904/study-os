package com.studyos.bl.model;

public class Instructor extends AcademicPerson {
    private String designation;

    public Instructor() {
    }

    public Instructor(int personId,
                      String name,
                      String email,
                      String department,
                      String officeNumber,
                      String officeHours,
                      String designation) {
        super(personId, name, email, department, officeNumber, officeHours);
        this.designation = designation;
    }

    @Override
    public String getRoleCategory() {
        if (designation != null && !designation.isBlank()) {
            return "Instructor — " + designation;
        }
        return "Instructor";
    }

    @Override
    public String getLocationSummary() {
        return "Office " + officeNumber + " • " + officeHours;
    }

    @Override
    public String getContactCardText() {
        return String.format(
                "%s (%s)%nDepartment: %s%nFaculty Office: %s%nConsultation Hours: %s%nAcademic Email: %s",
                name,
                designation != null && !designation.isBlank() ? designation : "Faculty Instructor",
                department != null && !department.isBlank() ? department : "Computer Science",
                officeNumber,
                officeHours,
                email
        );
    }

    public String getDesignation() {
        return designation;
    }

    public void setDesignation(String designation) {
        this.designation = designation;
    }
}
