package com.tennisclub.tennis_club_manager.notification;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailNotificationRepository extends JpaRepository<EmailNotification, UUID> {

    List<EmailNotification> findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(
            NotificationStatus status,
            int maxRetries
    );

    long deleteByStatusAndSentAtBefore(NotificationStatus status, OffsetDateTime cutoff);
}
