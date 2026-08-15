package com.clgexam.server.repository;

import com.clgexam.server.domain.LoginAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LoginAuditRepository extends JpaRepository<LoginAuditEntity, Long> {
}
