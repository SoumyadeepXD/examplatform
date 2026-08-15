package com.clgexam.server.repository;

import com.clgexam.server.domain.ViolationFootageEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ViolationFootageRepository extends JpaRepository<ViolationFootageEntity, Long> {
    Optional<ViolationFootageEntity> findByViolation_Id(Long violationId);
}
