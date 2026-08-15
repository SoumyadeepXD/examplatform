package com.clgexam.server.service;

import com.clgexam.server.domain.LoginAuditEntity;
import com.clgexam.server.repository.LoginAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginAuditService {

    private final LoginAuditRepository repository;

    public LoginAuditService(LoginAuditRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String raw, String enrollment, String registration, boolean success, String reason) {
        repository.save(new LoginAuditEntity(raw, enrollment, registration, success, reason));
    }
}
