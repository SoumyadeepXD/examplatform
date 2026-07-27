package com.clgexam.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "students",
        uniqueConstraints = @UniqueConstraint(columnNames = {"enrollment_no", "registration_no"})
)
public class StudentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_no", nullable = false, length = 50)
    private String enrollmentNo;

    @Column(name = "registration_no", nullable = false, length = 50)
    private String registrationNo;

    @Column(nullable = false, length = 100)
    private String department;

    @Column(nullable = false, length = 50)
    private String course;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected StudentEntity() {
    }

    public StudentEntity(String enrollmentNo, String registrationNo, String department, String course, String name) {
        this.enrollmentNo = enrollmentNo;
        this.registrationNo = registrationNo;
        this.department = department;
        this.course = course;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getEnrollmentNo() {
        return enrollmentNo;
    }

    public String getRegistrationNo() {
        return registrationNo;
    }

    public String getDepartment() {
        return department;
    }

    public String getCourse() {
        return course;
    }

    public String getName() {
        return name;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
