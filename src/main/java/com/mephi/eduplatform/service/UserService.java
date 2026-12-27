package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.UserDtos.CreateUserRequest;
import com.mephi.eduplatform.dto.UserDtos.UpdateUserRequest;
import com.mephi.eduplatform.dto.UserDtos.UserResponse;
import com.mephi.eduplatform.entity.CourseReview;
import com.mephi.eduplatform.entity.Enrollment;
import com.mephi.eduplatform.entity.LessonProgress;
import com.mephi.eduplatform.entity.Notification;
import com.mephi.eduplatform.entity.Profile;
import com.mephi.eduplatform.entity.QuizSubmission;
import com.mephi.eduplatform.entity.Submission;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.CourseReviewRepository;
import com.mephi.eduplatform.repository.EnrollmentRepository;
import com.mephi.eduplatform.repository.LessonProgressRepository;
import com.mephi.eduplatform.repository.NotificationRepository;
import com.mephi.eduplatform.repository.QuizSubmissionRepository;
import com.mephi.eduplatform.repository.SubmissionRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SubmissionRepository submissionRepository;
    private final QuizSubmissionRepository quizSubmissionRepository;
    private final CourseReviewRepository courseReviewRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final NotificationRepository notificationRepository;

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Пользователь с email '" + email + "' уже существует");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setRole(request.role());
        user.setCreatedAt(Instant.now());

        Profile profile = new Profile();
        profile.setBio(trimToNull(request.bio()));
        profile.setAvatarUrl(trimToNull(request.avatarUrl()));
        profile.setPhone(trimToNull(request.phone()));
        user.setProfile(profile);

        User saved = userRepository.saveAndFlush(user);
        log.info("User #{} created: {} ({})", saved.getId(), saved.getEmail(), saved.getRole());
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        List<User> users = role == null
                ? userRepository.findAllByOrderByNameAsc()
                : userRepository.findAllByRoleOrderByNameAsc(role);
        return users.stream().map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = getEntity(id);
        String email = normalizeEmail(request.email());
        userRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("Пользователь с email '" + email + "' уже существует");
                });

        user.setName(request.name().trim());
        user.setEmail(email);
        user.setRole(request.role());

        Profile profile = user.getProfile();
        if (profile == null) {
            profile = new Profile();
            user.setProfile(profile);
        }
        profile.setBio(trimToNull(request.bio()));
        profile.setAvatarUrl(trimToNull(request.avatarUrl()));
        profile.setPhone(trimToNull(request.phone()));

        User saved = userRepository.saveAndFlush(user);
        log.info("User #{} updated", saved.getId());
        return UserResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        User user = getEntity(id);
        if (courseRepository.existsByTeacherId(id)) {
            throw new ConflictException("Нельзя удалить пользователя #" + id
                    + ": он является преподавателем одного или нескольких курсов");
        }

        List<Enrollment> enrollments = new ArrayList<>(user.getEnrollments());
        user.getEnrollments().clear();
        enrollmentRepository.deleteAll(enrollments);

        List<Submission> submissions = new ArrayList<>(user.getSubmissions());
        user.getSubmissions().clear();
        submissionRepository.deleteAll(submissions);

        List<QuizSubmission> quizSubmissions = new ArrayList<>(user.getQuizSubmissions());
        user.getQuizSubmissions().clear();
        quizSubmissionRepository.deleteAll(quizSubmissions);

        List<CourseReview> reviews = new ArrayList<>(user.getReviews());
        user.getReviews().clear();
        courseReviewRepository.deleteAll(reviews);

        List<LessonProgress> progress = new ArrayList<>(user.getLessonProgress());
        user.getLessonProgress().clear();
        lessonProgressRepository.deleteAll(progress);

        List<Notification> notifications = new ArrayList<>(user.getNotifications());
        user.getNotifications().clear();
        notificationRepository.deleteAll(notifications);

        userRepository.delete(user);
        userRepository.flush();
        log.info("User #{} and dependent learning data deleted", id);
    }

    public User getEntity(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь", id));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
