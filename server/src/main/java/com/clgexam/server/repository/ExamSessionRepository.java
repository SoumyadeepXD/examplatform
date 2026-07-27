package com.clgexam.server.repository;

import com.clgexam.server.domain.ExamSessionEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ExamSessionRepository extends JpaRepository<ExamSessionEntity, Long> {
    Optional<ExamSessionEntity> findByStudent_IdAndExam_Id(Long studentId, Long examId);

    @org.springframework.data.jpa.repository.Query("SELECT s FROM ExamSessionEntity s JOIN s.exam e WHERE s.status = :status AND e.endTime < :now")
    java.util.List<ExamSessionEntity> findActiveSessionsAfterEndTime(
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now
    );

    java.util.List<ExamSessionEntity> findByExam_IdAndStatusIn(Long examId, java.util.List<String> statuses);

    @org.springframework.data.jpa.repository.Query("SELECT s FROM ExamSessionEntity s WHERE s.status = :status AND s.lastHeartbeat < :threshold")
    java.util.List<ExamSessionEntity> findSessionsWithMissedHeartbeats(
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("threshold") java.time.LocalDateTime threshold
    );

    @org.springframework.data.jpa.repository.Query("SELECT s FROM ExamSessionEntity s JOIN FETCH s.student WHERE s.exam.id = :examId")
    java.util.List<ExamSessionEntity> findByExam_Id(@org.springframework.data.repository.query.Param("examId") Long examId);
}
