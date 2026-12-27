package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Submission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    List<Submission> findByAssignmentIdOrderBySubmittedAtDesc(Long assignmentId);

    List<Submission> findByStudentIdOrderBySubmittedAtDesc(Long studentId);

    List<Submission> findAllByOrderBySubmittedAtDesc();

    boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);
}
