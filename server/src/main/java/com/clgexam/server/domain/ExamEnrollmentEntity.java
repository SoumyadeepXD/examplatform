package com.clgexam.server.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "exam_enrollment",
        uniqueConstraints = @UniqueConstraint(columnNames = {"exam_id", "student_id"})
)
public class ExamEnrollmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_id", nullable = false)
    private ExamEntity exam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    protected ExamEnrollmentEntity() {
    }

    public ExamEnrollmentEntity(ExamEntity exam, StudentEntity student) {
        this.exam = exam;
        this.student = student;
    }

    public Long getId() {
        return id;
    }

    public ExamEntity getExam() {
        return exam;
    }

    public StudentEntity getStudent() {
        return student;
    }
}
