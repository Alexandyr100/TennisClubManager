package com.tennisclub.tennis_club_manager.notification;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tennisclub.tennis_club_manager.match.MatchNotificationPort;

@Service
public class DatabaseNotificationService implements NotificationPublisher, MatchNotificationPort {

    private final EmailNotificationRepository notificationRepository;

    public DatabaseNotificationService(EmailNotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Override
    @Transactional
    public void scheduleNotification(
            UUID clubId,
            UUID recipientUserId,
            String eventType,
            Map<String, Object> templateData
    ) {
        Objects.requireNonNull(clubId, "clubId is required");
        Objects.requireNonNull(recipientUserId, "recipientUserId is required");
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType is required");
        }

        Map<String, Object> sanitizedPayload = sanitize(templateData);
        sanitizedPayload.put("eventType", eventType.trim());
        sanitizedPayload.put("clubId", clubId.toString());
        EmailNotification notification = new EmailNotification(
                clubId,
                recipientUserId,
                eventType.trim(),
                sanitizedPayload
        );
        notificationRepository.save(notification);
    }

    private Map<String, Object> sanitize(Map<String, Object> templateData) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (templateData == null) {
            return result;
        }
        for (Map.Entry<String, Object> entry : templateData.entrySet()) {
            String key = entry.getKey();
            if (key == null || isSensitiveKey(key)) {
                continue;
            }
            Object value = entry.getValue();
            if (value != null) {
                result.put(key, value);
            }
        }
        return result;
    }

    private boolean isSensitiveKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        return lower.contains("password") || lower.contains("secret") || lower.contains("token");
    }
}
