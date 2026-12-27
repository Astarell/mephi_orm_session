package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.QuizSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuizSubmissionRepository extends JpaRepository<QuizSubmission, Long> {

    List<QuizSubmission> findByQuizIdOrderByTakenAtDesc(Long quizId);

    List<QuizSubmission> findByStudentIdOrderByTakenAtDesc(Long studentId);
}
