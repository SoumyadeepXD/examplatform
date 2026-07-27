package com.clgexam.server.repository;

import com.clgexam.server.domain.ProblemEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProblemRepository extends JpaRepository<ProblemEntity, Long> {

    boolean existsByIdAndExam_Id(Long problemId, Long examId);

    List<ProblemEntity> findByExam_Id(Long examId);
}
