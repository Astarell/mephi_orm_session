package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CatalogDtos.CategoryRequest;
import com.mephi.eduplatform.dto.CatalogDtos.CategoryResponse;
import com.mephi.eduplatform.dto.CatalogDtos.TagRequest;
import com.mephi.eduplatform.dto.CatalogDtos.TagResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.ReviewDtos.NotificationResponse;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewRequest;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewResponse;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.NotificationRepository;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class ReviewAndNotificationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private ReviewService reviewService;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private TagService tagService;
    @Autowired
    private CertificateService certificateService;
    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void reviewCrudRequiresEnrollmentNotifiesTeacherAndPreventsDuplicates() {
        Fixture fixture = data.createCourseFixture();

        assertThatThrownBy(() -> reviewService.addReview(fixture.course().id(), fixture.student().id(),
                new ReviewRequest(5, "Not enrolled yet")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не записан на курс");
        assertThatThrownBy(() -> reviewService.addReview(fixture.course().id(), fixture.teacher().id(),
                new ReviewRequest(5, "Teacher cannot review")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не является студентом");
        assertThatThrownBy(() -> reviewService.addReview(999_999L, fixture.student().id(),
                new ReviewRequest(5, "No course")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Курс");

        enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        ReviewResponse created = reviewService.addReview(fixture.course().id(), fixture.student().id(),
                new ReviewRequest(5, "  Отличный курс  "));

        assertThat(created.rating()).isEqualTo(5);
        assertThat(created.comment()).isEqualTo("Отличный курс");
        assertThat(created.courseId()).isEqualTo(fixture.course().id());
        assertThat(created.courseTitle()).isEqualTo(fixture.course().title());
        assertThat(created.studentId()).isEqualTo(fixture.student().id());
        assertThat(created.studentName()).isEqualTo(fixture.student().name());
        assertThat(created.createdAt()).isNotNull();

        assertThatThrownBy(() -> reviewService.addReview(fixture.course().id(), fixture.student().id(),
                new ReviewRequest(4, "Second review")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже оставил отзыв");

        assertThat(reviewService.get(created.id()).comment()).isEqualTo("Отличный курс");
        assertThat(reviewService.listByCourse(fixture.course().id()))
                .extracting(ReviewResponse::id).containsExactly(created.id());
        assertThat(reviewService.listByStudent(fixture.student().id()))
                .extracting(ReviewResponse::id).containsExactly(created.id());

        ReviewResponse updated = reviewService.update(created.id(), new ReviewRequest(4, "Updated comment"));
        assertThat(updated.rating()).isEqualTo(4);
        assertThat(updated.comment()).isEqualTo("Updated comment");

        List<NotificationResponse> teacherNotifications = notificationService.listByUser(fixture.teacher().id());
        assertThat(teacherNotifications)
                .filteredOn(n -> n.type() == NotificationType.REVIEW_RECEIVED)
                .singleElement()
                .satisfies(n -> assertThat(n.message()).contains(fixture.student().name(), "5/5"));

        reviewService.delete(created.id());
        assertThatThrownBy(() -> reviewService.get(created.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Отзыв");
        assertThat(reviewService.listByCourse(fixture.course().id())).isEmpty();
    }

    @Test
    void reviewListingRejectsUnknownParents() {
        assertThatThrownBy(() -> reviewService.listByCourse(999_999L))
                .isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("Курс");
        assertThatThrownBy(() -> reviewService.listByStudent(999_999L))
                .isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("Пользователь");
        assertThatThrownBy(() -> reviewService.update(999_999L, new ReviewRequest(3, "No review")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> reviewService.delete(999_999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void notificationsCanBeReadMarkedReadListedAndDeleted() {
        Fixture fixture = data.createCourseFixture();
        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        enrollmentService.complete(enrollment.id());

        List<NotificationResponse> notifications = notificationService.listByUser(fixture.student().id());
        assertThat(notifications).hasSize(2);
        assertThat(notifications).allMatch(n -> !n.read());

        NotificationResponse first = notifications.getFirst();
        NotificationResponse marked = notificationService.markRead(first.id());
        assertThat(marked.read()).isTrue();
        assertThat(notificationService.get(first.id()).read()).isTrue();

        assertThat(notificationService.markAllRead(fixture.student().id())).isEqualTo(1);
        assertThat(notificationService.markAllRead(fixture.student().id())).isZero();
        assertThat(notificationService.listByUser(fixture.student().id())).allMatch(NotificationResponse::read);

        notificationService.delete(first.id());
        assertThat(notificationRepository.existsById(first.id())).isFalse();
        assertThatThrownBy(() -> notificationService.get(first.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Уведомление");
        assertThatThrownBy(() -> notificationService.delete(first.id()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> notificationService.markRead(first.id()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> notificationService.markAllRead(999_999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Пользователь");
        assertThatThrownBy(() -> notificationService.listByUser(999_999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void categoryCrudEnforcesUniqueNameAndProtectsReferencedCategory() {
        CategoryResponse created = categoryService.create(new CategoryRequest("  Unique category  ", "  Desc  "));
        assertThat(created.name()).isEqualTo("Unique category");
        assertThat(created.description()).isEqualTo("Desc");
        assertThat(categoryService.get(created.id()).name()).isEqualTo("Unique category");
        assertThat(categoryService.list()).extracting(CategoryResponse::id).contains(created.id());

        assertThatThrownBy(() -> categoryService.create(new CategoryRequest("unique CATEGORY", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже существует");

        CategoryResponse second = categoryService.create(new CategoryRequest("Second category", "   "));
        assertThat(second.description()).isNull();
        assertThatThrownBy(() -> categoryService.update(second.id(), new CategoryRequest("UNIQUE category", null)))
                .isInstanceOf(ConflictException.class);

        CategoryResponse renamed = categoryService.update(second.id(), new CategoryRequest("SECOND category", "New"));
        assertThat(renamed.name()).isEqualTo("SECOND category");
        assertThat(renamed.description()).isEqualTo("New");

        Fixture fixture = data.createCourseFixture();
        assertThatThrownBy(() -> categoryService.delete(fixture.category().id()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("привязаны курсы");

        categoryService.delete(second.id());
        assertThatThrownBy(() -> categoryService.get(second.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Категория");
        assertThatThrownBy(() -> categoryService.update(second.id(), new CategoryRequest("Ghost", null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> categoryService.delete(second.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void tagCrudEnforcesUniqueNameAndDetachesOnDelete() {
        TagResponse created = tagService.create(new TagRequest("  Spring Boot  "));
        assertThat(created.name()).isEqualTo("Spring Boot");
        assertThat(tagService.get(created.id()).name()).isEqualTo("Spring Boot");
        assertThat(tagService.list()).extracting(TagResponse::id).contains(created.id());

        assertThatThrownBy(() -> tagService.create(new TagRequest("spring boot")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже существует");

        TagResponse second = tagService.create(new TagRequest("Kotlin"));
        assertThatThrownBy(() -> tagService.update(second.id(), new TagRequest("SPRING BOOT")))
                .isInstanceOf(ConflictException.class);
        TagResponse renamed = tagService.update(second.id(), new TagRequest("kotlin"));
        assertThat(renamed.name()).isEqualTo("kotlin");

        tagService.delete(second.id());
        assertThatThrownBy(() -> tagService.get(second.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Тег");
        assertThatThrownBy(() -> tagService.update(second.id(), new TagRequest("ghost")))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> tagService.delete(second.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void certificateServiceValidatesEnrollmentCompletionAndStudents() {
        Fixture fixture = data.createCourseFixture();
        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        assertThatThrownBy(() -> enrollmentService.getCertificate(enrollment.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Сертификат");

        enrollmentService.complete(enrollment.id());
        assertThatThrownBy(() -> certificateService.get(999_999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Сертификат");
        assertThatThrownBy(() -> certificateService.listByStudent(999_999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Пользователь");
        assertThat(certificateService.listByStudent(fixture.secondStudent().id())).isEmpty();
        assertThatThrownBy(() -> enrollmentService.getCertificate(999_999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Запись на курс");
    }
}
