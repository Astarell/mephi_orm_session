package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.EnrollmentDtos.CertificateResponse;
import com.mephi.eduplatform.entity.Certificate;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CertificateRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CertificateService {

    private final CertificateRepository certificateRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public CertificateResponse get(Long id) {
        Certificate certificate = certificateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Сертификат", id));
        return CertificateResponse.from(certificate);
    }

    @Transactional(readOnly = true)
    public List<CertificateResponse> listByStudent(Long studentId) {
        if (!userRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Пользователь", studentId);
        }
        return certificateRepository.findByEnrollmentStudentIdOrderByIssuedAtDesc(studentId).stream()
                .map(CertificateResponse::from)
                .toList();
    }
}
