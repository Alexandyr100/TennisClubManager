package com.tennisclub.tennis_club_manager.training;

import org.springframework.stereotype.Component;
import com.tennisclub.tennis_club_manager.notification.NotificationEventType;
import com.tennisclub.tennis_club_manager.notification.NotificationPublisher;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTraining;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
public class TrainingNotifier {

    static final String RECIPIENT_ROLE = "recipientRole";
    static final String COACH = "coach";

    private static final Set<GroupEnrollment.EnrollmentStatus> ACTIVE = Set.of(
            GroupEnrollment.EnrollmentStatus.main,
            GroupEnrollment.EnrollmentStatus.reserve
    );

    private final NotificationPublisher publisher;
    private final NotificationRecipientPort recipientPort;
    private final GroupEnrollmentRepository enrollmentRepository;

    public TrainingNotifier(
            NotificationPublisher publisher,
            NotificationRecipientPort recipientPort,
            GroupEnrollmentRepository enrollmentRepository
    ) {
        this.publisher = publisher;
        this.recipientPort = recipientPort;
        this.enrollmentRepository = enrollmentRepository;
    }

    public void groupEnrolled(GroupTraining training, GroupEnrollment enrollment) {
        UUID playerId = enrollment.getPlayerId();
        Map<String, Object> data = groupPayload(training, null);
        if (enrollment.getStatus() == GroupEnrollment.EnrollmentStatus.main) {
            send(training.getClubId(), playerId, NotificationEventType.GROUP_ENROLLED_MAIN, data);
            send(training.getClubId(), training.getCoachId(), NotificationEventType.GROUP_ENROLLED_MAIN,
                    forCoach(data, training.getClubId(), playerId));
            return;
        }
        data.put("queuePosition", enrollment.getQueuePosition());
        send(training.getClubId(), playerId, NotificationEventType.GROUP_ENROLLED_RESERVE, data);
    }

    public void groupEnrollmentCancelled(GroupTraining training, UUID playerId) {
        Map<String, Object> data = groupPayload(training, "Играчът се отписа от тренировката.");
        send(training.getClubId(), playerId, NotificationEventType.GROUP_ENROLLMENT_CANCELLED, data);
        send(training.getClubId(), training.getCoachId(), NotificationEventType.GROUP_ENROLLMENT_CANCELLED,
                forCoach(data, training.getClubId(), playerId));
    }

    public void reservePromoted(GroupTraining training, UUID playerId) {
        Map<String, Object> data = groupPayload(training, "Освободи се място в основния списък.");
        send(training.getClubId(), playerId, NotificationEventType.RESERVE_PROMOTED, data);
        send(training.getClubId(), training.getCoachId(), NotificationEventType.RESERVE_PROMOTED,
                forCoach(data, training.getClubId(), playerId));
    }

    public void groupTrainingUpdated(GroupTraining training, UUID previousCoachId) {
        Map<String, Object> data = groupPayload(training, "Администраторът промени детайлите на тренировката.");
        for (UUID playerId : activePlayers(training)) {
            send(training.getClubId(), playerId, NotificationEventType.TRAINING_UPDATED, data);
        }
        send(training.getClubId(), training.getCoachId(), NotificationEventType.TRAINING_UPDATED, asCoach(data));
        if (previousCoachId != null && !previousCoachId.equals(training.getCoachId())) {
            Map<String, Object> previous = asCoach(data);
            if (data.containsKey("coachName")) {
                previous.put("coachName", data.get("coachName"));
            }
            previous.put("reason", "Тренировката беше преназначена на друг треньор.");
            send(training.getClubId(), previousCoachId, NotificationEventType.TRAINING_UPDATED, previous);
        }
    }

    public void groupTrainingCancelled(GroupTraining training) {
        Map<String, Object> data = groupPayload(training, "Администраторът отмени тренировката.");
        for (UUID playerId : activePlayers(training)) {
            send(training.getClubId(), playerId, NotificationEventType.TRAINING_CANCELLED, data);
        }
        send(training.getClubId(), training.getCoachId(), NotificationEventType.TRAINING_CANCELLED, asCoach(data));
    }

    public void individualBooked(IndividualTraining training, UUID playerId) {
        Map<String, Object> data = individualPayload(training, null);
        send(training.getClubId(), playerId, NotificationEventType.INDIVIDUAL_BOOKED, data);
        send(training.getClubId(), training.getCoachId(), NotificationEventType.INDIVIDUAL_BOOKED,
                forCoach(data, training.getClubId(), playerId));
    }

    public void individualCancelled(IndividualTraining training, UUID playerId, boolean cancelledByCoach) {
        String reason = cancelledByCoach
                ? "Треньорът отмени резервацията."
                : "Играчът отмени резервацията.";
        Map<String, Object> data = individualPayload(training, reason);
        send(training.getClubId(), playerId, NotificationEventType.INDIVIDUAL_CANCELLED, data);
        send(training.getClubId(), training.getCoachId(), NotificationEventType.INDIVIDUAL_CANCELLED,
                forCoach(data, training.getClubId(), playerId));
    }

    public void individualSlotRemoved(IndividualTraining training) {
        Map<String, Object> data = individualPayload(training, "Треньорът премахна свободния час от графика.");
        send(training.getClubId(), training.getCoachId(), NotificationEventType.INDIVIDUAL_SLOT_REMOVED, asCoach(data));
    }

    private List<UUID> activePlayers(GroupTraining training) {
        if (training.getId() == null) {
            return List.of();
        }
        return enrollmentRepository.findByGroupTrainingIdAndStatusIn(training.getId(), ACTIVE)
                .stream()
                .map(GroupEnrollment::getPlayerId)
                .toList();
    }

    private Map<String, Object> groupPayload(GroupTraining training, String reason) {
        Map<String, Object> data = basePayload(
                training.getClubId(),
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                reason
        );
        data.put("trainingId", training.getId());
        data.put("level", training.getLevel());
        return data;
    }

    private Map<String, Object> individualPayload(IndividualTraining training, String reason) {
        Map<String, Object> data = basePayload(
                training.getClubId(),
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                reason
        );
        data.put("slotId", training.getId());
        return data;
    }

    private Map<String, Object> basePayload(
            UUID clubId,
            UUID coachId,
            LocalDate date,
            LocalTime start,
            LocalTime end,
            String reason
    ) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("scheduledDate", Objects.toString(date, null));
        data.put("startTime", Objects.toString(start, null));
        data.put("endTime", Objects.toString(end, null));
        nameOf(coachId, clubId).ifPresent(name -> data.put("coachName", name));
        if (reason != null) {
            data.put("reason", reason);
        }
        return data;
    }

    private Map<String, Object> forCoach(Map<String, Object> data, UUID clubId, UUID playerId) {
        Map<String, Object> coachData = asCoach(data);
        nameOf(playerId, clubId).ifPresent(name -> coachData.put("playerName", name));
        return coachData;
    }

    private Map<String, Object> asCoach(Map<String, Object> data) {
        Map<String, Object> coachData = new LinkedHashMap<>(data);
        coachData.remove("coachName");
        coachData.put(RECIPIENT_ROLE, COACH);
        return coachData;
    }

    private Optional<String> nameOf(UUID userId, UUID clubId) {
        if (userId == null || clubId == null) {
            return Optional.empty();
        }
        return recipientPort.findRecipient(userId, clubId)
                .map(NotificationRecipientPort.RecipientInfo::fullName)
                .filter(name -> !name.isBlank());
    }

    private void send(UUID clubId, UUID recipientId, String eventType, Map<String, Object> data) {
        if (clubId == null || recipientId == null) {
            return;
        }
        publisher.scheduleNotification(clubId, recipientId, eventType, data);
    }
}
