package com.tennisclub.tennis_club_manager.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort.RecipientInfo;

class EmailDispatchWorkerTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-15T12:00:00Z");

    private EmailNotificationRepository repository;
    private NotificationRecipientPort recipientPort;
    private BrevoApiClient brevoApiClient;
    private EmailDispatchWorker worker;

    @BeforeEach
    void setUp() {
        repository = mock(EmailNotificationRepository.class);
        recipientPort = mock(NotificationRecipientPort.class);
        brevoApiClient = mock(BrevoApiClient.class);
        when(brevoApiClient.isConfigured()).thenReturn(true);
        worker = new EmailDispatchWorker(
                repository,
                recipientPort,
                new NotificationTemplateRenderer(),
                brevoApiClient,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void dispatchesPendingNotificationAndMarksSentOnBrevoSuccess() {
        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EmailNotification notification = new EmailNotification(
                clubId,
                userId,
                NotificationEventType.RESERVE_PROMOTED,
                Map.of("scheduledDate", "2026-11-20", "startTime", "18:00")
        );

        when(repository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, 3))
                .thenReturn(List.of(notification));
        when(recipientPort.findRecipient(userId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(userId, "player@example.com", "Иван Петров", "ТК Хасково")));
        when(brevoApiClient.sendEmail(eq("player@example.com"), eq("Иван Петров"), anyString(), anyString()))
                .thenReturn(true);

        worker.dispatchPendingNotifications();

        assertEquals(NotificationStatus.sent, notification.getStatus());
        assertEquals(LocalDateTime.ofInstant(FIXED_NOW, ZoneOffset.UTC), notification.getSentAt());
        assertEquals(0, notification.getRetryCount());
        verify(repository).save(notification);
    }

    @Test
    void keepsNotificationPendingAndIncrementsRetryCountWhenBrevoUnavailable() {
        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EmailNotification notification = new EmailNotification(
                clubId,
                userId,
                NotificationEventType.INDIVIDUAL_BOOKED,
                Map.of("scheduledDate", "2026-11-20")
        );

        when(repository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, 3))
                .thenReturn(List.of(notification));
        when(recipientPort.findRecipient(userId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(userId, "player@example.com", "Иван Петров", "ТК Хасково")));
        when(brevoApiClient.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(false);

        worker.dispatchPendingNotifications();

        assertEquals(NotificationStatus.pending, notification.getStatus());
        assertEquals(1, notification.getRetryCount());
        assertNull(notification.getSentAt());
        verify(repository).save(notification);
    }

    @Test
    void marksNotificationFailedAfterThirdFailedAttempt() {
        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EmailNotification notification = new EmailNotification(
                clubId,
                userId,
                NotificationEventType.MATCH_CANCELLED,
                Map.of()
        );
        notification.setRetryCount(2);

        when(repository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, 3))
                .thenReturn(List.of(notification));
        when(recipientPort.findRecipient(userId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(userId, "player@example.com", "Иван Петров", "ТК Хасково")));
        when(brevoApiClient.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(false);

        worker.dispatchPendingNotifications();

        assertEquals(NotificationStatus.failed, notification.getStatus());
        assertEquals(3, notification.getRetryCount());
        verify(repository).save(notification);
    }

    @Test
    void leavesNotificationsUntouchedWhileBrevoKeyIsMissing() {
        when(brevoApiClient.isConfigured()).thenReturn(false);

        worker.dispatchPendingNotifications();

        verifyNoInteractions(repository, recipientPort);
        verify(brevoApiClient, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void oneBrokenNotificationDoesNotStopTheRest() {
        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EmailNotification broken = new EmailNotification(clubId, userId, NotificationEventType.MATCH_ACCEPTED, Map.of());
        EmailNotification healthy = new EmailNotification(clubId, userId, NotificationEventType.MATCH_CONFIRMED, Map.of());

        when(repository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, 3))
                .thenReturn(List.of(broken, healthy));
        when(recipientPort.findRecipient(userId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(userId, "player@example.com", "Иван Петров", "ТК Хасково")));
        when(brevoApiClient.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(true);
        when(repository.save(broken)).thenThrow(new IllegalStateException("database unavailable"));

        worker.dispatchPendingNotifications();

        assertEquals(NotificationStatus.sent, healthy.getStatus());
        verify(repository).save(healthy);
    }

    @Test
    void addsRecipientsClubNameToEmailWithoutChangingStoredPayload() {
        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EmailNotification notification = new EmailNotification(
                clubId,
                userId,
                NotificationEventType.MATCH_ACCEPTED,
                Map.of("clubId", clubId.toString(), "scheduledDate", "2027-01-20", "scheduledTime", "18:00")
        );

        when(repository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, 3))
                .thenReturn(List.of(notification));
        when(recipientPort.findRecipient(userId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(userId, "player@example.com", "Иван Петров", "ТК Хасково")));
        when(brevoApiClient.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(true);

        worker.dispatchPendingNotifications();

        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(brevoApiClient).sendEmail(eq("player@example.com"), eq("Иван Петров"), anyString(), html.capture());
        assertTrue(html.getValue().contains("<strong>Клуб:</strong> ТК Хасково"));
        assertFalse(html.getValue().contains(clubId.toString()));
        assertFalse(notification.getPayload().containsKey("clubName"));
    }

    @Test
    void keepsClubNameAlreadyPresentInPayload() {
        UUID clubId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        EmailNotification notification = new EmailNotification(
                clubId,
                userId,
                NotificationEventType.TRAINING_CANCELLED,
                Map.of("clubName", "ТК Ямбол", "scheduledDate", "2027-01-20")
        );

        when(repository.findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, 3))
                .thenReturn(List.of(notification));
        when(recipientPort.findRecipient(userId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(userId, "player@example.com", "Иван Петров", "ТК Хасково")));
        when(brevoApiClient.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(true);

        worker.dispatchPendingNotifications();

        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(brevoApiClient).sendEmail(anyString(), anyString(), anyString(), html.capture());
        assertTrue(html.getValue().contains("<strong>Клуб:</strong> ТК Ямбол"));
        assertFalse(html.getValue().contains("ТК Хасково"));
    }

    @Test
    void cleanupDeletesSentNotificationsOlderThanThirtyDays() {
        LocalDateTime expectedCutoff = LocalDateTime.ofInstant(FIXED_NOW, ZoneOffset.UTC).minusDays(30);
        when(repository.deleteByStatusAndSentAtBefore(NotificationStatus.sent, expectedCutoff))
                .thenReturn(5L);

        long deleted = worker.cleanupOldSentNotifications();

        assertEquals(5L, deleted);
        verify(repository).deleteByStatusAndSentAtBefore(eq(NotificationStatus.sent), eq(expectedCutoff));
    }
}
