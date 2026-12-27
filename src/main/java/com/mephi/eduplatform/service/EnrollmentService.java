package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.EnrollmentDtos.CertificateResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.entity.Certificate;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Enrollment;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.EnrollmentStatus;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CertificateRepository;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.EnrollmentRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final CertificateRepository certificateRepository;
    private final NotificationService notificationService;

    @Transactional
    public EnrollmentResponse enroll(Long courseId, Long studentId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Курс", courseId));
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь", studentId));
        if (student.getRole() != Role.STUDENT) {
            throw new BadRequestException("Записаться на курс может только пользователь с ролью STUDENT; роль #"
                    + studentId + ": " + student.getRole());
        }
        if (enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new ConflictException("Студент #" + studentId + " уже записан на курс #" + courseId);
        }

        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(student);
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setEnrolledAt(Instant.now());
        course.addEnrollment(enrollment);

        Enrollment saved = enrollmentRepository.saveAndFlush(enrollment);
        notificationService.notify(student, NotificationType.ENROLLMENT,
                "Запись на курс подтверждена",
                "Вы записаны на курс «" + course.getTitle() + "».");
        log.info("Student #{} enrolled in course #{} (enrollment #{})", studentId, courseId, saved.getId());
        return EnrollmentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse get(Long id) {
        return EnrollmentResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> listByCourse(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResourceNotFoundException("Курс", courseId);
        }
        return enrollmentRepository.findByCourseIdOrderByEnrolledAtAsc(courseId).stream()
                .map(EnrollmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> listByStudent(Long studentId) {
        requireUser(studentId);
        return enrollmentRepository.findByStudentIdOrderByEnrolledAtDesc(studentId).stream()
                .map(EnrollmentResponse::from)
                .toList();
    }

    @Transactional
    public EnrollmentResponse complete(Long id) {
        Enrollment enrollment = getEntity(id);
        if (enrollment.getStatus() == EnrollmentStatus.COMPLETED) {
            throw new ConflictException("Запись на курс #" + id + " уже завершена");
        }
        if (enrollment.getStatus() == EnrollmentStatus.CANCELLED) {
            throw new BadRequestException("Нельзя завершить отмененную запись на курс #" + id);
        }

        Instant now = Instant.now();
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        enrollment.setCompletedAt(now);

        if (enrollment.getCertificate() == null) {
            Certificate certificate = new Certificate();
            int year = now.atZone(ZoneOffset.UTC).getYear();
            certificate.setCertificateNumber("CERT-%d-%06d".formatted(year, enrollment.getId()));
            certificate.setIssuedAt(now);
            enrollment.setCertificate(certificate);
        }

        Enrollment saved = enrollmentRepository.saveAndFlush(enrollment);
        notificationService.notify(enrollment.getStudent(), NotificationType.COURSE_COMPLETED,
                "Курс завершен",
                "Вы завершили курс «" + enrollment.getCourse().getTitle() + "». Сертификат: "
                        + saved.getCertificate().getCertificateNumber() + ".");
        log.info("Enrollment #{} completed; certificate {} issued", id, saved.getCertificate().getCertificateNumber());
        return EnrollmentResponse.from(saved);
    }

    @Transactional
    public void unenroll(Long id) {
        Enrollment enrollment = getEntity(id);
        Long studentId = enrollment.getStudent().getId();
        Long courseId = enrollment.getCourse().getId();

        enrollment.getCourse().removeEnrollment(enrollment);
        enrollmentRepository.flush();
        log.info("Enrollment #{} deleted (student #{}, course #{})", id, studentId, courseId);
    }

    @Transactional(readOnly = true)
    public CertificateResponse getCertificate(Long enrollmentId) {
        Enrollment enrollment = getEntity(enrollmentId);
        Certificate certificate = enrollment.getCertificate();
        if (certificate == null) {
            throw new ResourceNotFoundException("Сертификат для записи на курс #" + enrollmentId + " не найден");
        }
        log.debug("Certificate #{} found for enrollment #{}", certificate.getId(), enrollmentId);
        return CertificateResponse.from(certificate);
    }

    private Enrollment getEntity(Long id) {
        return enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Запись на курс", id));
    }

    private void requireUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Пользователь", userId);
        }
    }
}
