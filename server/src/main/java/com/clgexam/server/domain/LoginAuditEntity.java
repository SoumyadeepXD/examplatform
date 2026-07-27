package com.clgexam.server.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "login_audit")
public class LoginAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "raw_qr_payload", nullable = false, columnDefinition = "TEXT")
    private String rawQrPayload;

    @Column(name = "parsed_enrollment_no", length = 50)
    private String parsedEnrollmentNo;

    @Column(name = "parsed_registration_no", length = 50)
    private String parsedRegistrationNo;

    @Column(nullable = false)
    private boolean success;

    @Column(length = 200)
    private String reason;

    @Column(name = "timestamp", nullable = false, insertable = false, updatable = false)
    private LocalDateTime timestamp;

    protected LoginAuditEntity() {
    }

    public LoginAuditEntity(
            String rawQrPayload,
            String parsedEnrollmentNo,
            String parsedRegistrationNo,
            boolean success,
            String reason
    ) {
        this.rawQrPayload = rawQrPayload;
        this.parsedEnrollmentNo = parsedEnrollmentNo;
        this.parsedRegistrationNo = parsedRegistrationNo;
        this.success = success;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public String getRawQrPayload() {
        return rawQrPayload;
    }

    public String getParsedEnrollmentNo() {
        return parsedEnrollmentNo;
    }

    public String getParsedRegistrationNo() {
        return parsedRegistrationNo;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
