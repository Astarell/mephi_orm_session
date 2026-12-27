package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    List<Certificate> findByEnrollmentStudentIdOrderByIssuedAtDesc(Long studentId);

    boolean existsByEnrollmentId(Long enrollmentId);
}
