package com.clgexam.server.repository;

import com.clgexam.server.domain.StudentEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<StudentEntity, Long> {

    boolean existsByEnrollmentNoAndRegistrationNo(String enrollmentNo, String registrationNo);

    Optional<StudentEntity> findByEnrollmentNoAndRegistrationNo(String enrollmentNo, String registrationNo);
}
