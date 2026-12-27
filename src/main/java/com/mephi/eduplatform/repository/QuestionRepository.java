package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    Optional<Question> findTopByQuizIdOrderByOrderIndexDesc(Long quizId);
}
