package com.tennisclub.tennis_club_manager.notification;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class NotificationTemplateRenderer {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    public record RenderedEmail(String subject, String htmlContent) {
    }

    public RenderedEmail render(String eventType, String recipientName, Map<String, Object> payload) {
        Map<String, Object> data = payload != null ? payload : Map.of();
        String greeting = (recipientName != null && !recipientName.isBlank())
                ? "Здравейте, " + escapeHtml(recipientName) + ","
                : "Здравейте,";

        boolean toCoach = "coach".equalsIgnoreCase(stringValue(data, "recipientRole"));
        String coachSubject = toCoach ? resolveCoachSubject(eventType) : null;
        String coachHeadline = toCoach ? resolveCoachHeadline(eventType) : null;
        String subject = coachSubject != null ? coachSubject : resolveSubject(eventType);
        String headline = coachHeadline != null ? coachHeadline : resolveHeadline(eventType, data);
        String detailsHtml = buildDetailsHtml(data);

        String html = "<p>" + greeting + "</p>"
                + "<p>" + headline + "</p>"
                + detailsHtml
                + "<p>Поздрави,<br/>Tennis Club Platform</p>";

        return new RenderedEmail(subject, html);
    }

    private String resolveSubject(String eventType) {
        if (eventType == null) {
            return "Известие от тенис клуба";
        }
        return switch (eventType) {
            case NotificationEventType.GROUP_ENROLLED_MAIN ->
                    "Потвърдено основно място за групова тренировка";
            case NotificationEventType.GROUP_ENROLLED_RESERVE ->
                    "Записване като резерва за групова тренировка";
            case NotificationEventType.GROUP_ENROLLMENT_CANCELLED ->
                    "Отменено записване за групова тренировка";
            case NotificationEventType.RESERVE_PROMOTED ->
                    "Потвърдено място за групова тренировка";
            case NotificationEventType.TRAINING_UPDATED ->
                    "Промяна в графика на групова тренировка";
            case NotificationEventType.TRAINING_CANCELLED ->
                    "Отменена групова тренировка";
            case NotificationEventType.INDIVIDUAL_BOOKED ->
                    "Потвърдена индивидуална тренировка";
            case NotificationEventType.INDIVIDUAL_CANCELLED ->
                    "Отменена индивидуална тренировка";
            case NotificationEventType.INDIVIDUAL_SLOT_REMOVED ->
                    "Премахнат свободен час за индивидуална тренировка";
            case NotificationEventType.MATCH_ACCEPTED ->
                    "Приета покана за тенис мач";
            case NotificationEventType.MATCH_UPDATED ->
                    "Промяна в графика на тенис мач";
            case NotificationEventType.MATCH_RESULT_SUBMITTED ->
                    "Въведен резултат от тенис мач";
            case NotificationEventType.MATCH_CONFIRMED ->
                    "Потвърден резултат и обновен Elo рейтинг";
            case NotificationEventType.MATCH_CANCELLED ->
                    "Отменен тенис мач";
            default -> "Известие от тенис клуба";
        };
    }

    private String resolveCoachSubject(String eventType) {
        return switch (eventType != null ? eventType : "") {
            case NotificationEventType.GROUP_ENROLLED_MAIN -> "Нов участник в групова тренировка";
            case NotificationEventType.GROUP_ENROLLMENT_CANCELLED -> "Отписан участник от групова тренировка";
            case NotificationEventType.RESERVE_PROMOTED -> "Промяна в основния списък на групова тренировка";
            case NotificationEventType.INDIVIDUAL_BOOKED -> "Резервиран индивидуален час";
            case NotificationEventType.INDIVIDUAL_CANCELLED -> "Отменена резервация на индивидуален час";
            default -> null;
        };
    }

    private String resolveCoachHeadline(String eventType) {
        return switch (eventType != null ? eventType : "") {
            case NotificationEventType.GROUP_ENROLLED_MAIN ->
                    "Има нов <strong>основен участник</strong> във вашата групова тренировка.";
            case NotificationEventType.GROUP_ENROLLMENT_CANCELLED ->
                    "Участник се отписа от вашата групова тренировка.";
            case NotificationEventType.RESERVE_PROMOTED ->
                    "Играч от резервния списък премина в <strong>основния списък</strong> на вашата групова тренировка.";
            case NotificationEventType.INDIVIDUAL_BOOKED ->
                    "Ваш свободен час за индивидуална тренировка беше резервиран.";
            case NotificationEventType.INDIVIDUAL_CANCELLED ->
                    "Резервацията за ваш индивидуален час беше отменена и часът отново е свободен.";
            default -> null;
        };
    }

    private String resolveHeadline(String eventType, Map<String, Object> data) {
        String queuePosition = stringValue(data, "queuePosition");
        return switch (eventType != null ? eventType : "") {
            case NotificationEventType.GROUP_ENROLLED_MAIN ->
                    "Успешно сте записани като <strong>основен участник</strong> в групова тренировка.";
            case NotificationEventType.GROUP_ENROLLED_RESERVE -> queuePosition != null
                    ? "Записани сте в <strong>резервния списък</strong> (позиция №" + escapeHtml(queuePosition)
                            + ") за групова тренировка."
                    : "Записани сте в <strong>резервния списък</strong> за групова тренировка.";
            case NotificationEventType.GROUP_ENROLLMENT_CANCELLED ->
                    "Записването за групова тренировка беше отменено.";
            case NotificationEventType.RESERVE_PROMOTED ->
                    "Преместени сте от резервния в <strong>основния списък</strong> за групова тренировка.";
            case NotificationEventType.TRAINING_UPDATED ->
                    "Има промяна в детайлите на планирана групова тренировка.";
            case NotificationEventType.TRAINING_CANCELLED ->
                    "Планираната групова тренировка беше отменена.";
            case NotificationEventType.INDIVIDUAL_BOOKED ->
                    "Индивидуалната тренировка беше успешно резервирана.";
            case NotificationEventType.INDIVIDUAL_CANCELLED ->
                    "Резервацията за индивидуална тренировка беше отменена.";
            case NotificationEventType.INDIVIDUAL_SLOT_REMOVED ->
                    "Свободният час за индивидуална тренировка беше премахнат от графика.";
            case NotificationEventType.MATCH_ACCEPTED ->
                    "Поканата за мач беше приета.";
            case NotificationEventType.MATCH_UPDATED ->
                    "Датата или часът на мача бяха променени.";
            case NotificationEventType.MATCH_RESULT_SUBMITTED ->
                    "Въведен е резултат от мач, който очаква потвърждение от администратор.";
            case NotificationEventType.MATCH_CONFIRMED ->
                    "Резултатът от мача беше потвърден и клубният Elo рейтинг е обновен.";
            case NotificationEventType.MATCH_CANCELLED ->
                    "Планираният мач беше отменен.";
            default -> "Има нова промяна по ваше участие в клуба.";
        };
    }

    private String buildDetailsHtml(Map<String, Object> data) {
        StringBuilder sb = new StringBuilder();
        appendItem(sb, "Клуб", stringValue(data, "clubName"));
        appendItem(sb, "Дата", formatDate(firstPresent(data, "scheduledDate", "date")));
        appendItem(sb, "Час", resolveTime(data));
        appendItem(sb, "Ниво", stringValue(data, "level"));
        appendItem(sb, "Треньор", stringValue(data, "coachName"));
        appendItem(sb, "Играч", stringValue(data, "playerName"));
        appendItem(sb, "Резултат", stringValue(data, "score"));
        appendItem(sb, "Причина", stringValue(data, "reason"));
        if (sb.isEmpty()) {
            return "";
        }
        return "<ul>" + sb + "</ul>";
    }

    private String resolveTime(Map<String, Object> data) {
        String start = formatTime(stringValue(data, "startTime"));
        String end = formatTime(stringValue(data, "endTime"));
        if (start != null && end != null) {
            return start + " - " + end;
        }
        return formatTime(firstPresent(data, "scheduledTime", "time", "startTime"));
    }

    private String formatDate(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value).format(DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            return value;
        }
    }

    private String formatTime(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalTime.parse(value).format(TIME_FORMAT);
        } catch (DateTimeParseException ex) {
            return value;
        }
    }

    private void appendItem(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) {
            sb.append("<li><strong>")
                    .append(label)
                    .append(":</strong> ")
                    .append(escapeHtml(value))
                    .append("</li>");
        }
    }

    private String firstPresent(Map<String, Object> data, String... keys) {
        for (String key : keys) {
            String value = stringValue(data, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String stringValue(Map<String, Object> data, String key) {
        Object value = data.get(key);
        if (value == null) {
            return null;
        }
        String str = value.toString().trim();
        return str.isEmpty() ? null : str;
    }

    static String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
