package com.tennisclub.tennis_club_manager.notification;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.tennisclub.tennis_club_manager.notification.NotificationTemplateRenderer.RenderedEmail;

class NotificationTemplateRendererTest {

    private final NotificationTemplateRenderer renderer = new NotificationTemplateRenderer();

    @Test
    void rendersAllFourteenEventTypesWithDetailsAndHtmlEscaping() {
        List<String> events = List.of(
                NotificationEventType.GROUP_ENROLLED_MAIN,
                NotificationEventType.GROUP_ENROLLED_RESERVE,
                NotificationEventType.GROUP_ENROLLMENT_CANCELLED,
                NotificationEventType.RESERVE_PROMOTED,
                NotificationEventType.TRAINING_UPDATED,
                NotificationEventType.TRAINING_CANCELLED,
                NotificationEventType.INDIVIDUAL_BOOKED,
                NotificationEventType.INDIVIDUAL_CANCELLED,
                NotificationEventType.INDIVIDUAL_SLOT_REMOVED,
                NotificationEventType.MATCH_ACCEPTED,
                NotificationEventType.MATCH_UPDATED,
                NotificationEventType.MATCH_RESULT_SUBMITTED,
                NotificationEventType.MATCH_CONFIRMED,
                NotificationEventType.MATCH_CANCELLED
        );

        Map<String, Object> payload = Map.of(
                "clubName", "ТК <София>",
                "scheduledDate", "2026-11-20",
                "startTime", "18:00",
                "endTime", "19:00",
                "queuePosition", 1,
                "reason", "Промяна на треньор"
        );

        for (String event : events) {
            RenderedEmail rendered = renderer.render(event, "Иван Петров", payload);
            assertFalse(rendered.subject().isBlank(), "Subject should not be blank for " + event);
            assertTrue(rendered.htmlContent().contains("Иван Петров"));
            assertTrue(rendered.htmlContent().contains("2026-11-20"));
            assertTrue(rendered.htmlContent().contains("18:00 - 19:00"));
            assertTrue(rendered.htmlContent().contains("ТК &lt;София&gt;"));
            assertFalse(rendered.htmlContent().contains("ТК <София>"));
        }
    }
}
