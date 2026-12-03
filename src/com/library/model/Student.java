package com.library.model;

/**
 * Student class represents a library member/student.
 * Demonstrates OOP principles: private fields, constructors, and public getters/setters.
 */
public class Student {
    private String studentId;
    private String name;
    private String department;
    private String contactNumber;

    // Default constructor
    public Student() {
    }

    // Parameterized constructor
    public Student(String studentId, String name, String department, String contactNumber) {
        this.studentId = studentId;
        this.name = name;
        this.department = department;
        this.contactNumber = contactNumber;
    }

    // Getters and Setters
    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }
}
