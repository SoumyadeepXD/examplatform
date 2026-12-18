package com.clgexam.server.repository;

import com.clgexam.server.domain.SubmissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<SubmissionEntity, Long> {
    java.util.Optional<SubmissionEntity> findByStudent_IdAndProblem_IdAndExam_IdAndVerdict(
            Long studentId, Long problemId, Long examId, com.clgexam.common.model.Verdict verdict
    );

    java.util.List<SubmissionEntity> findByExam_IdAndVerdictNot(Long examId, com.clgexam.common.model.Verdict verdict);

    java.util.List<SubmissionEntity> findByExam_IdAndVerdictNotOrderBySubmittedAtDesc(Long examId, com.clgexam.common.model.Verdict verdict);
}
