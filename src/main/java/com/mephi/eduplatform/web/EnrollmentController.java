package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.EnrollmentDtos.CertificateResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.service.EnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Enrollments", description = "Записи на курс: завершение обучения, сертификат, отчисление")
@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    @Operation(summary = "Получить запись на курс по id")
    @GetMapping("/{id}")
    public EnrollmentResponse get(@PathVariable Long id) {
        return enrollmentService.get(id);
    }

    @Operation(summary = "Завершить курс и выдать сертификат (1:1 с записью на курс)")
    @PostMapping("/{id}/complete")
    public EnrollmentResponse complete(@PathVariable Long id) {
        return enrollmentService.complete(id);
    }

    @Operation(summary = "Получить сертификат по записи на курс")
    @GetMapping("/{id}/certificate")
    public CertificateResponse certificate(@PathVariable Long id) {
        return enrollmentService.getCertificate(id);
    }

    @Operation(summary = "Отписаться от курса (удалить запись; сертификат удаляется каскадно)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unenroll(@PathVariable Long id) {
        enrollmentService.unenroll(id);
    }
}
