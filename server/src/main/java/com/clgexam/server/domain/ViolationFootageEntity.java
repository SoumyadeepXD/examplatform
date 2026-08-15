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
@Table(name = "violation_footage")
public class ViolationFootageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "violation_id", nullable = false)
    private ViolationEntity violation;

    @Column(name = "file_path", nullable = false, length = 500)
    private String filePath;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt = LocalDateTime.now();

    protected ViolationFootageEntity() {
    }

    public ViolationFootageEntity(ViolationEntity violation, String filePath, int durationSeconds) {
        this.violation = violation;
        this.filePath = filePath;
        this.durationSeconds = durationSeconds;
        this.uploadedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public ViolationEntity getViolation() {
        return violation;
    }

    public String getFilePath() {
        return filePath;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }
}
