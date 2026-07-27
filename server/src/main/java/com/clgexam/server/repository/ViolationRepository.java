package com.clgexam.server.repository;

import com.clgexam.server.domain.ViolationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ViolationRepository extends JpaRepository<ViolationEntity, Long> {
    long countBySession_IdAndType(Long sessionId, String type);

    @org.springframework.data.jpa.repository.Query("SELECT v FROM ViolationEntity v JOIN FETCH v.session s JOIN FETCH s.student st WHERE s.exam.id = :examId ORDER BY v.timestamp DESC")
    java.util.List<ViolationEntity> findByExamId(@org.springframework.data.repository.query.Param("examId") Long examId);
}
