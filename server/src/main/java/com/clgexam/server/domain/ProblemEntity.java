package com.clgexam.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "problems")
public class ProblemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_id", nullable = false)
    private ExamEntity exam;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String statement;

    @Column(columnDefinition = "TEXT")
    private String constraints;

    @Column(name = "starter_code_java", columnDefinition = "TEXT")
    private String starterCodeJava;

    @Column(name = "starter_code_cpp", columnDefinition = "TEXT")
    private String starterCodeCpp;

    @Column(name = "starter_code_python", columnDefinition = "TEXT")
    private String starterCodePython;

    @Column(name = "time_limit_ms", nullable = false)
    private int timeLimitMs = 2000;

    @Column(name = "memory_limit_mb", nullable = false)
    private int memoryLimitMb = 256;

    protected ProblemEntity() {
    }

    public ProblemEntity(
            ExamEntity exam,
            String title,
            String statement,
            String constraints,
            String starterCodeJava,
            String starterCodeCpp,
            String starterCodePython,
            int timeLimitMs,
            int memoryLimitMb
    ) {
        this.exam = exam;
        this.title = title;
        this.statement = statement;
        this.constraints = constraints;
        this.starterCodeJava = starterCodeJava;
        this.starterCodeCpp = starterCodeCpp;
        this.starterCodePython = starterCodePython;
        this.timeLimitMs = timeLimitMs;
        this.memoryLimitMb = memoryLimitMb;
    }

    public Long getId() {
        return id;
    }

    public ExamEntity getExam() {
        return exam;
    }

    public String getTitle() {
        return title;
    }

    public String getStatement() {
        return statement;
    }

    public String getConstraints() {
        return constraints;
    }

    public String getStarterCodeJava() {
        return starterCodeJava;
    }

    public String getStarterCodeCpp() {
        return starterCodeCpp;
    }

    public String getStarterCodePython() {
        return starterCodePython;
    }

    public int getTimeLimitMs() {
        return timeLimitMs;
    }

    public int getMemoryLimitMb() {
        return memoryLimitMb;
    }
}
