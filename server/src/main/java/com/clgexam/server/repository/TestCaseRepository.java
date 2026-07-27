package com.clgexam.server.repository;

import com.clgexam.server.domain.TestCaseEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestCaseRepository extends JpaRepository<TestCaseEntity, Long> {

    List<TestCaseEntity> findByProblem_IdOrderByIdAsc(Long problemId);
}
