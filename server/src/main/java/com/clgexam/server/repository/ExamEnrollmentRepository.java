package com.clgexam.server.repository;

import com.clgexam.server.domain.ExamEnrollmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamEnrollmentRepository extends JpaRepository<ExamEnrollmentEntity, Long> {

    boolean existsByExam_IdAndStudent_Id(Long examId, Long studentId);

    @org.springframework.data.jpa.repository.Query("SELECT e FROM ExamEnrollmentEntity e JOIN FETCH e.student WHERE e.exam.id = :examId")
    java.util.List<ExamEnrollmentEntity> findByExam_Id(@org.springframework.data.repository.query.Param("examId") Long examId);
}
