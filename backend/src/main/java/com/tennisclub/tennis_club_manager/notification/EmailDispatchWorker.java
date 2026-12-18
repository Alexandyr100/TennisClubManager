package com.tennisclub.tennis_club_manager.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort.RecipientInfo;
import com.tennisclub.tennis_club_manager.notification.NotificationTemplateRenderer.RenderedEmail;

@Component
public class EmailDispatchWorker {

    static final int MAX_RETRIES = 3;
    static final long SENT_RETENTION_DAYS = 30L;

    private static final Logger log = LoggerFactory.getLogger(EmailDispatchWorker.class);

    private final EmailNotificationRepository notificationRepository;
    private final NotificationRecipientPort recipientPort;
    private final NotificationTemplateRenderer templateRenderer;
    private final BrevoApiClient brevoApiClient;
    private final Clock clock;
    private final AtomicBoolean missingKeyReported = new AtomicBoolean(false);

    @Autowired
    public EmailDispatchWorker(
            EmailNotificationRepository notificationRepository,
            NotificationRecipientPort recipientPort,
            NotificationTemplateRenderer templateRenderer,
            BrevoApiClient brevoApiClient
    ) {
        this(notificationRepository, recipientPort, templateRenderer, brevoApiClient, Clock.systemUTC());
    }

    EmailDispatchWorker(
            EmailNotificationRepository notificationRepository,
            NotificationRecipientPort recipientPort,
            NotificationTemplateRenderer templateRenderer,
            BrevoApiClient brevoApiClient,
            Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.recipientPort = recipientPort;
        this.templateRenderer = templateRenderer;
        this.brevoApiClient = brevoApiClient;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${notifications.dispatch.fixed-delay-ms:10000}")
    public void dispatchPendingNotifications() {
        if (!brevoApiClient.isConfigured()) {
            if (missingKeyReported.compareAndSet(false, true)) {
                log.warn("BREVO_API_KEY is not configured; email notifications stay pending until it is set");
            }
            return;
        }
        missingKeyReported.set(false);

        List<EmailNotification> pending = notificationRepository
                .findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(NotificationStatus.pending, MAX_RETRIES);

        for (EmailNotification notification : pending) {
            try {
                processNotification(notification);
            } catch (RuntimeException ex) {
                log.warn("Could not dispatch email notification {}: {}", notification.getId(), ex.getMessage());
            }
        }
    }

    @Scheduled(cron = "${notifications.cleanup.cron:0 0 3 * * *}")
    @Transactional
    public long cleanupOldSentNotifications() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(SENT_RETENTION_DAYS);
        long deleted = notificationRepository.deleteByStatusAndSentAtBefore(NotificationStatus.sent, cutoff);
        if (deleted > 0) {
            log.info("Deleted {} sent email notifications older than {} days", deleted, SENT_RETENTION_DAYS);
        }
        return deleted;
    }

    private void processNotification(EmailNotification notification) {
        Optional<RecipientInfo> recipientOpt = recipientPort.findRecipient(
                notification.getUserId(),
                notification.getClubId()
        );

        if (recipientOpt.isEmpty()) {
            log.warn("Recipient {} not found in club {} for notification {}",
                    notification.getUserId(), notification.getClubId(), notification.getId());
            notification.recordFailure(MAX_RETRIES);
            notificationRepository.save(notification);
            return;
        }

        RecipientInfo recipient = recipientOpt.get();
        RenderedEmail rendered = templateRenderer.render(
                notification.getEventType(),
                recipient.fullName(),
                withClubName(notification.getPayload(), recipient.clubName())
        );

        boolean delivered = brevoApiClient.sendEmail(
                recipient.email(),
                recipient.fullName(),
                rendered.subject(),
                rendered.htmlContent()
        );

        if (delivered) {
            notification.markSent(LocalDateTime.now(clock));
        } else {
            notification.recordFailure(MAX_RETRIES);
        }
        notificationRepository.save(notification);
    }

    private Map<String, Object> withClubName(Map<String, Object> payload, String clubName) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (payload != null) {
            data.putAll(payload);
        }
        Object existing = data.get("clubName");
        boolean missing = existing == null || existing.toString().isBlank();
        if (missing && clubName != null && !clubName.isBlank()) {
            data.put("clubName", clubName);
        }
        return data;
    }
}
