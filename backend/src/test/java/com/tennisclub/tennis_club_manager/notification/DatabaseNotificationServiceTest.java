package com.tennisclub.tennis_club_manager.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.tennisclub.tennis_club_manager.match.MatchNotificationPort;

class DatabaseNotificationServiceTest {

    @Test
    void scheduleNotificationPersistsPendingOutboxRowAndStripsSensitiveKeys() {
        EmailNotificationRepository repo = mock(EmailNotificationRepository.class);
        DatabaseNotificationService service = new DatabaseNotificationService(repo);
        MatchNotificationPort matchPort = service;

        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        matchPort.scheduleNotification(
                clubId,
                userId,
                NotificationEventType.MATCH_ACCEPTED,
                Map.of(
                        "scheduledDate", "2026-12-20",
                        "scheduledTime", "18:00",
                        "password", "should-never-be-stored",
                        "resetToken", "secret-token"
                )
        );

        ArgumentCaptor<EmailNotification> captor = ArgumentCaptor.forClass(EmailNotification.class);
        verify(repo).save(captor.capture());

        EmailNotification saved = captor.getValue();
        assertEquals(clubId, saved.getClubId());
        assertEquals(userId, saved.getUserId());
        assertEquals(NotificationEventType.MATCH_ACCEPTED, saved.getEventType());
        assertEquals(NotificationStatus.pending, saved.getStatus());
        assertEquals(0, saved.getRetryCount());
        assertEquals("2026-12-20", saved.getPayload().get("scheduledDate"));
        assertEquals(NotificationEventType.MATCH_ACCEPTED, saved.getPayload().get("eventType"));
        assertEquals(clubId.toString(), saved.getPayload().get("clubId"));
        assertFalse(saved.getPayload().containsKey("password"));
        assertFalse(saved.getPayload().containsKey("resetToken"));
    }
}
