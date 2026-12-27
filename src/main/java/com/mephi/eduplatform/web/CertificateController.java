package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.EnrollmentDtos.CertificateResponse;
import com.mephi.eduplatform.service.CertificateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Certificates", description = "Сертификаты о завершении курса")
@RestController
@RequestMapping("/api/certificates")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService certificateService;

    @Operation(summary = "Получить сертификат по id")
    @GetMapping("/{id}")
    public CertificateResponse get(@PathVariable Long id) {
        return certificateService.get(id);
    }
}
