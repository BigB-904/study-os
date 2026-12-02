package com.studyos.bl.model;

public class TeachingAssistant extends AcademicPerson {
    private String assignedLab;

    public TeachingAssistant() {
    }

    public TeachingAssistant(int personId,
                             String name,
                             String email,
                             String department,
                             String officeNumber,
                             String officeHours,
                             String assignedLab) {
        super(personId, name, email, department, officeNumber, officeHours);
        this.assignedLab = assignedLab;
    }

    @Override
    public String getRoleCategory() {
        if (assignedLab != null && !assignedLab.isBlank()) {
            return "TA — " + assignedLab;
        }
        return "Teaching Assistant";
    }

    @Override
    public String getLocationSummary() {
        String labPart = (assignedLab != null && !assignedLab.isBlank()) ? " (" + assignedLab + ")" : "";
        return "Room " + officeNumber + labPart + " • " + officeHours;
    }

    @Override
    public String getContactCardText() {
        return String.format(
                "%s (Teaching Assistant)%nDepartment: %s%nAssigned Lab: %s%nHelp-Desk Room: %s%nHelp-Desk Hours: %s%nEmail: %s",
                name,
                department != null && !department.isBlank() ? department : "Computer Science",
                assignedLab != null && !assignedLab.isBlank() ? assignedLab : "General Computing Lab",
                officeNumber,
                officeHours,
                email
        );
    }

    public String getAssignedLab() {
        return assignedLab;
    }

    public void setAssignedLab(String assignedLab) {
        this.assignedLab = assignedLab;
    }
}
