package com.tennisclub.tennis_club_manager.training;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import com.tennisclub.tennis_club_manager.notification.NotificationEventType;
import com.tennisclub.tennis_club_manager.notification.NotificationPublisher;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort.RecipientInfo;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTraining;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TrainingNotifierTest {

    @Mock
    private NotificationPublisher publisher;

    @Mock
    private NotificationRecipientPort recipientPort;

    @Mock
    private GroupEnrollmentRepository enrollmentRepository;

    private TrainingNotifier notifier;

    private final UUID clubId = UUID.randomUUID();
    private final UUID trainingId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final LocalDate date = LocalDate.now().plusDays(5);

    @BeforeEach
    void setUp() {
        notifier = new TrainingNotifier(publisher, recipientPort, enrollmentRepository);
        when(recipientPort.findRecipient(coachId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(coachId, "coach@test.local", "Георги Николов", "ТК Хасково")));
        when(recipientPort.findRecipient(playerId, clubId))
                .thenReturn(Optional.of(new RecipientInfo(playerId, "player@test.local", "Мария Тодорова", "ТК Хасково")));
    }

    private GroupTraining training() {
        GroupTraining training = new GroupTraining(clubId, coachId, date, LocalTime.of(18, 0), LocalTime.of(19, 30), "Средно");
        ReflectionTestUtils.setField(training, "id", trainingId);
        return training;
    }

    private void activePlayers(UUID... playerIds) {
        List<GroupEnrollment> enrollments = Arrays.stream(playerIds)
                .map(id -> new GroupEnrollment(trainingId, id, GroupEnrollment.EnrollmentStatus.main, null))
                .toList();
        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(eq(trainingId), anyCollection()))
                .thenReturn(enrollments);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> payloadSentTo(UUID recipientId, String eventType) {
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(publisher).scheduleNotification(eq(clubId), eq(recipientId), eq(eventType), captor.capture());
        return captor.getValue();
    }

    @Test
    void mainEnrolmentNotifiesPlayerAndCoach() {
        GroupEnrollment enrollment = new GroupEnrollment(UUID.randomUUID(), playerId, GroupEnrollment.EnrollmentStatus.main, null);

        notifier.groupEnrolled(training(), enrollment);

        Map<String, Object> toPlayer = payloadSentTo(playerId, NotificationEventType.GROUP_ENROLLED_MAIN);
        assertEquals(date.toString(), toPlayer.get("scheduledDate"));
        assertEquals("18:00", toPlayer.get("startTime"));
        assertEquals("19:30", toPlayer.get("endTime"));
        assertEquals("Средно", toPlayer.get("level"));
        assertEquals("Георги Николов", toPlayer.get("coachName"));
        assertFalse(toPlayer.containsKey("recipientRole"));

        Map<String, Object> toCoach = payloadSentTo(coachId, NotificationEventType.GROUP_ENROLLED_MAIN);
        assertEquals("coach", toCoach.get("recipientRole"));
        assertEquals("Мария Тодорова", toCoach.get("playerName"));
        assertFalse(toCoach.containsKey("coachName"));
    }

    @Test
    void reserveEnrolmentNotifiesOnlyThePlayerWithQueuePosition() {
        GroupEnrollment enrollment = new GroupEnrollment(UUID.randomUUID(), playerId, GroupEnrollment.EnrollmentStatus.reserve, 3);

        notifier.groupEnrolled(training(), enrollment);

        Map<String, Object> toPlayer = payloadSentTo(playerId, NotificationEventType.GROUP_ENROLLED_RESERVE);
        assertEquals(3, toPlayer.get("queuePosition"));
        verify(publisher, never()).scheduleNotification(eq(clubId), eq(coachId), any(), anyMap());
    }

    @Test
    void promotionNotifiesPromotedPlayerAndCoachWithReason() {
        notifier.reservePromoted(training(), playerId);

        Map<String, Object> toPlayer = payloadSentTo(playerId, NotificationEventType.RESERVE_PROMOTED);
        assertEquals("Освободи се място в основния списък.", toPlayer.get("reason"));
        Map<String, Object> toCoach = payloadSentTo(coachId, NotificationEventType.RESERVE_PROMOTED);
        assertEquals("Мария Тодорова", toCoach.get("playerName"));
    }

    @Test
    void enrolmentCancellationNotifiesPlayerAndCoach() {
        notifier.groupEnrollmentCancelled(training(), playerId);

        payloadSentTo(playerId, NotificationEventType.GROUP_ENROLLMENT_CANCELLED);
        payloadSentTo(coachId, NotificationEventType.GROUP_ENROLLMENT_CANCELLED);
    }

    @Test
    void updateWithNewCoachNotifiesPlayersNewCoachAndPreviousCoach() {
        UUID otherPlayer = UUID.randomUUID();
        UUID previousCoach = UUID.randomUUID();

        activePlayers(playerId, otherPlayer);

        notifier.groupTrainingUpdated(training(), previousCoach);

        payloadSentTo(playerId, NotificationEventType.TRAINING_UPDATED);
        payloadSentTo(otherPlayer, NotificationEventType.TRAINING_UPDATED);
        assertEquals("coach", payloadSentTo(coachId, NotificationEventType.TRAINING_UPDATED).get("recipientRole"));
        Map<String, Object> toPrevious = payloadSentTo(previousCoach, NotificationEventType.TRAINING_UPDATED);
        assertEquals("Тренировката беше преназначена на друг треньор.", toPrevious.get("reason"));
        assertEquals("Георги Николов", toPrevious.get("coachName"));
        verify(publisher, times(4)).scheduleNotification(any(), any(), any(), anyMap());
    }

    @Test
    void updateWithSameCoachDoesNotNotifyCoachTwice() {
        activePlayers();

        notifier.groupTrainingUpdated(training(), coachId);

        verify(publisher, times(1)).scheduleNotification(eq(clubId), eq(coachId), eq(NotificationEventType.TRAINING_UPDATED), anyMap());
        verifyNoMoreInteractions(publisher);
    }

    @Test
    void cancellationNotifiesEveryActivePlayerAndCoach() {
        UUID otherPlayer = UUID.randomUUID();

        activePlayers(playerId, otherPlayer);

        notifier.groupTrainingCancelled(training());

        payloadSentTo(playerId, NotificationEventType.TRAINING_CANCELLED);
        payloadSentTo(otherPlayer, NotificationEventType.TRAINING_CANCELLED);
        payloadSentTo(coachId, NotificationEventType.TRAINING_CANCELLED);
    }

    private IndividualTraining individualTraining() {
        IndividualTraining training = new IndividualTraining(clubId, coachId, date, LocalTime.of(10, 0), LocalTime.of(11, 0));
        ReflectionTestUtils.setField(training, "id", trainingId);
        return training;
    }

    @Test
    void individualBookingNotifiesPlayerAndCoach() {
        IndividualTraining training = individualTraining();
        training.book(playerId);

        notifier.individualBooked(training, playerId);

        Map<String, Object> toPlayer = payloadSentTo(playerId, NotificationEventType.INDIVIDUAL_BOOKED);
        assertEquals(date.toString(), toPlayer.get("scheduledDate"));
        assertEquals("10:00", toPlayer.get("startTime"));
        assertEquals("11:00", toPlayer.get("endTime"));
        assertEquals("Георги Николов", toPlayer.get("coachName"));
        assertEquals(trainingId, toPlayer.get("slotId"));
        assertFalse(toPlayer.containsKey("reason"));
        assertFalse(toPlayer.containsKey("recipientRole"));

        Map<String, Object> toCoach = payloadSentTo(coachId, NotificationEventType.INDIVIDUAL_BOOKED);
        assertEquals("coach", toCoach.get("recipientRole"));
        assertEquals("Мария Тодорова", toCoach.get("playerName"));
        assertEquals(trainingId, toCoach.get("slotId"));
        assertFalse(toCoach.containsKey("coachName"));
        verify(publisher, times(2)).scheduleNotification(any(), any(), any(), anyMap());
    }

    @Test
    void individualCancellationByPlayerNotifiesBothSides() {
        IndividualTraining training = individualTraining();

        notifier.individualCancelled(training, playerId, false);

        Map<String, Object> toPlayer = payloadSentTo(playerId, NotificationEventType.INDIVIDUAL_CANCELLED);
        assertEquals("Играчът отмени резервацията.", toPlayer.get("reason"));
        assertEquals("10:00", toPlayer.get("startTime"));
        assertEquals(trainingId, toPlayer.get("slotId"));

        Map<String, Object> toCoach = payloadSentTo(coachId, NotificationEventType.INDIVIDUAL_CANCELLED);
        assertEquals("coach", toCoach.get("recipientRole"));
        assertEquals("Мария Тодорова", toCoach.get("playerName"));
        assertEquals("Играчът отмени резервацията.", toCoach.get("reason"));
    }

    @Test
    void individualCancellationByCoachExplainsWhoCancelled() {
        IndividualTraining training = individualTraining();

        notifier.individualCancelled(training, playerId, true);

        assertEquals("Треньорът отмени резервацията.",
                payloadSentTo(playerId, NotificationEventType.INDIVIDUAL_CANCELLED).get("reason"));
        assertEquals("Треньорът отмени резервацията.",
                payloadSentTo(coachId, NotificationEventType.INDIVIDUAL_CANCELLED).get("reason"));
    }

    @Test
    void removedSlotNotifiesOnlyTheCoach() {
        IndividualTraining training = individualTraining();

        notifier.individualSlotRemoved(training);

        Map<String, Object> toCoach = payloadSentTo(coachId, NotificationEventType.INDIVIDUAL_SLOT_REMOVED);
        assertEquals("coach", toCoach.get("recipientRole"));
        assertEquals("Треньорът премахна свободния час от графика.", toCoach.get("reason"));
        assertEquals("10:00", toCoach.get("startTime"));
        assertEquals(trainingId, toCoach.get("slotId"));
        assertFalse(toCoach.containsKey("coachName"));
        verify(publisher, times(1)).scheduleNotification(any(), any(), any(), anyMap());
    }

    @Test
    void missingNamesDoNotStopTheNotification() {
        when(recipientPort.findRecipient(coachId, clubId)).thenReturn(Optional.empty());

        notifier.groupEnrollmentCancelled(training(), playerId);

        assertFalse(payloadSentTo(playerId, NotificationEventType.GROUP_ENROLLMENT_CANCELLED).containsKey("coachName"));
    }
}
