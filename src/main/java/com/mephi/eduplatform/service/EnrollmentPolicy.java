package com.mephi.eduplatform.service;

import com.mephi.eduplatform.entity.Enrollment;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.EnrollmentRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EnrollmentPolicy {

    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;

    public User requireStudent(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь", userId));
        if (user.getRole() != Role.STUDENT) {
            throw new BadRequestException("Пользователь #" + userId + " не является студентом (роль: "
                    + user.getRole() + ")");
        }
        return user;
    }

    public Enrollment requireEnrollment(Long studentId, Long courseId) {
        return enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new BadRequestException(
                        "Студент #" + studentId + " не записан на курс #" + courseId));
    }
}
