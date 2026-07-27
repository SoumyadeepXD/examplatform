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
import java.time.LocalDateTime;

@Entity
@Table(name = "violations")
public class ViolationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private ExamSessionEntity session;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(nullable = false, length = 10)
    private String severity = "SOFT";

    @Column(nullable = false)
    private LocalDateTime timestamp = LocalDateTime.now();

    protected ViolationEntity() {
    }

    public ViolationEntity(ExamSessionEntity session, String type, String detail) {
        this(session, type, detail, "SOFT");
    }

    public ViolationEntity(ExamSessionEntity session, String type, String detail, String severity) {
        this.session = session;
        this.type = type;
        this.detail = detail;
        this.severity = severity;
        this.timestamp = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public ExamSessionEntity getSession() {
        return session;
    }

    public String getType() {
        return type;
    }

    public String getDetail() {
        return detail;
    }

    public String getSeverity() {
        return severity;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
