package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.ReviewDtos.ReviewRequest;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewResponse;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.CourseReview;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.CourseReviewRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final CourseReviewRepository reviewRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final EnrollmentPolicy enrollmentPolicy;
    private final NotificationService notificationService;

    @Transactional
    public ReviewResponse addReview(Long courseId, Long studentId, ReviewRequest request) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Курс", courseId));
        User student = enrollmentPolicy.requireStudent(studentId);
        enrollmentPolicy.requireEnrollment(studentId, courseId);
        if (reviewRepository.existsByCourseIdAndStudentId(courseId, studentId)) {
            throw new ConflictException("Студент #" + studentId + " уже оставил отзыв о курсе #" + courseId);
        }

        CourseReview review = new CourseReview();
        review.setStudent(student);
        review.setRating(request.rating());
        review.setComment(request.comment().trim());
        review.setCreatedAt(Instant.now());
        course.addReview(review);

        CourseReview saved = reviewRepository.saveAndFlush(review);
        notificationService.notify(course.getTeacher(), NotificationType.REVIEW_RECEIVED,
                "Новый отзыв о курсе",
                "Студент " + student.getName() + " оставил отзыв о курсе «" + course.getTitle()
                        + "» с оценкой " + saved.getRating() + "/5.");
        log.info("Review #{} added to course #{} by student #{}", saved.getId(), courseId, studentId);
        return ReviewResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ReviewResponse get(Long id) {
        return ReviewResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> listByCourse(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResourceNotFoundException("Курс", courseId);
        }
        return reviewRepository.findByCourseIdOrderByCreatedAtDesc(courseId).stream()
                .map(ReviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> listByStudent(Long studentId) {
        if (!userRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Пользователь", studentId);
        }
        return reviewRepository.findByStudentIdOrderByCreatedAtDesc(studentId).stream()
                .map(ReviewResponse::from)
                .toList();
    }

    @Transactional
    public ReviewResponse update(Long id, ReviewRequest request) {
        CourseReview review = getEntity(id);
        review.setRating(request.rating());
        review.setComment(request.comment().trim());
        CourseReview saved = reviewRepository.saveAndFlush(review);
        log.info("Review #{} updated", id);
        return ReviewResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        CourseReview review = getEntity(id);
        Course course = review.getCourse();
        course.removeReview(review);
        reviewRepository.flush();
        log.info("Review #{} deleted", id);
    }

    private CourseReview getEntity(Long id) {
        return reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Отзыв", id));
    }
}
