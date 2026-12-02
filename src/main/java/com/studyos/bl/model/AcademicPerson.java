package com.studyos.bl.model;

public abstract class AcademicPerson {
    protected int personId;
    protected String name;
    protected String email;
    protected String department;
    protected String officeNumber;
    protected String officeHours;

    protected AcademicPerson() {
    }

    protected AcademicPerson(int personId,
                             String name,
                             String email,
                             String department,
                             String officeNumber,
                             String officeHours) {
        this.personId = personId;
        this.name = name;
        this.email = email;
        this.department = department;
        this.officeNumber = officeNumber;
        this.officeHours = officeHours;
    }

    public abstract String getRoleCategory();

    public abstract String getLocationSummary();

    public abstract String getContactCardText();

    public int getPersonId() {
        return personId;
    }

    public void setPersonId(int personId) {
        this.personId = personId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getOfficeNumber() {
        return officeNumber;
    }

    public void setOfficeNumber(String officeNumber) {
        this.officeNumber = officeNumber;
    }

    public String getOfficeHours() {
        return officeHours;
    }

    public void setOfficeHours(String officeHours) {
        this.officeHours = officeHours;
    }

    @Override
    public String toString() {
        return name + " (" + getRoleCategory() + " • " + officeNumber + ")";
    }
}
