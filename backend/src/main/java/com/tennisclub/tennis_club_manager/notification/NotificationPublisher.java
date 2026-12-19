package com.tennisclub.tennis_club_manager.notification;

import java.util.Map;
import java.util.UUID;

public interface NotificationPublisher {

    void scheduleNotification(
            UUID clubId,
            UUID recipientUserId,
            String eventType,
            Map<String, Object> templateData
    );
}
