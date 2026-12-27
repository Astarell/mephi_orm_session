package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.ReviewDtos.NotificationResponse;
import com.mephi.eduplatform.entity.Notification;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.NotificationRepository;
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
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Transactional
    public NotificationResponse notify(User recipient, NotificationType type, String title, String message) {
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setCreatedAt(Instant.now());
        Notification saved = notificationRepository.save(notification);
        log.debug("Notification #{} ({}) created for user #{}", saved.getId(), type, recipient.getId());
        return NotificationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listByUser(Long userId) {
        requireUser(userId);
        return notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public NotificationResponse get(Long id) {
        return NotificationResponse.from(getEntity(id));
    }

    @Transactional
    public NotificationResponse markRead(Long id) {
        Notification notification = getEntity(id);
        notification.setRead(true);
        log.debug("Notification #{} marked as read", id);
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllRead(Long userId) {
        requireUser(userId);
        List<Notification> notifications = notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(userId);
        int updated = 0;
        for (Notification notification : notifications) {
            if (!notification.isRead()) {
                notification.setRead(true);
                updated++;
            }
        }
        log.debug("{} notifications marked as read for user #{}", updated, userId);
        return updated;
    }

    @Transactional
    public void delete(Long id) {
        Notification notification = getEntity(id);
        notificationRepository.delete(notification);
        notificationRepository.flush();
        log.info("Notification #{} deleted", id);
    }

    private Notification getEntity(Long id) {
        return notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Уведомление", id));
    }

    private void requireUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Пользователь", userId);
        }
    }
}
