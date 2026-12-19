package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IndividualTrainingNotificationTest {

    @Mock
    private IndividualTrainingRepository trainingRepository;

    @Mock
    private GroupTrainingRepository groupTrainingRepository;

    @Mock
    private GroupEnrollmentRepository groupEnrollmentRepository;

    @Mock
    private TrainingActorLock trainingActorLock;

    @Mock
    private TrainingNotifier trainingNotifier;

    @InjectMocks
    private IndividualTrainingService service;

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID trainingId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    private IndividualTraining slot() {
        IndividualTraining training = new IndividualTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        when(trainingRepository.findByIdAndClubIdForUpdate(trainingId, clubId))
                .thenReturn(Optional.of(training));
        when(trainingRepository.save(any(IndividualTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        return training;
    }

    @Test
    void bookingNotifiesPlayerAndCoachAfterSaving() {
        IndividualTraining training = slot();

        service.bookSlot(clubId, trainingId, playerId);

        var order = inOrder(trainingRepository, trainingNotifier);
        order.verify(trainingRepository).save(training);
        order.verify(trainingNotifier).individualBooked(training, playerId);
    }

    @Test
    void playerCancellationNotifiesBothSidesWithTheCapturedPlayer() {
        IndividualTraining training = slot();
        training.book(playerId);

        service.cancelBooking(clubId, trainingId, playerId, false);

        verify(trainingNotifier).individualCancelled(training, playerId, false);
    }

    @Test
    void coachCancellationNotifiesBothSidesWithTheCapturedPlayer() {
        IndividualTraining training = slot();
        training.book(playerId);

        service.cancelBooking(clubId, trainingId, coachId, true);

        verify(trainingNotifier).individualCancelled(training, playerId, true);
    }

    @Test
    void refusedBookingSendsNothing() {
        IndividualTraining training = slot();
        training.book(UUID.randomUUID());

        assertThrows(IllegalStateException.class, () -> service.bookSlot(clubId, trainingId, playerId));

        verify(trainingNotifier, never()).individualBooked(any(), any());
    }

    @Test
    void refusedCancellationSendsNothing() {
        slot();

        assertThrows(IllegalStateException.class,
                () -> service.cancelBooking(clubId, trainingId, playerId, false));

        verify(trainingNotifier, never()).individualCancelled(any(), any(), anyBoolean());
    }

    @Test
    void updatingAFreeSlotSendsNothing() {
        slot();

        service.updateSlot(
                clubId,
                coachId,
                trainingId,
                LocalDate.now().plusDays(4),
                LocalTime.of(12, 0),
                LocalTime.of(13, 0)
        );

        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void removingAFreeSlotNotifiesTheCoachOnce() {
        IndividualTraining training = slot();

        service.cancelSlot(clubId, coachId, trainingId);

        verify(trainingNotifier).individualSlotRemoved(training);
        verifyNoMoreInteractions(trainingNotifier);
    }
}
