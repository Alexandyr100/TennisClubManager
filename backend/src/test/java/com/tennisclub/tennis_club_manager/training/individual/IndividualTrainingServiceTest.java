package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;

@ExtendWith(MockitoExtension.class)
class IndividualTrainingServiceTest {

    private static final List<IndividualTraining.TrainingStatus>
            ACTIVE = List.of(
            IndividualTraining.TrainingStatus.available,
            IndividualTraining.TrainingStatus.booked
    );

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

    private final LocalDate futureDate =
            LocalDate.now().plusDays(30);

    private IndividualTraining slot(
            LocalTime startTime,
            LocalTime endTime
    ) {
        return new IndividualTraining(
                clubId,
                coachId,
                futureDate,
                startTime,
                endTime
        );
    }

    private IndividualTraining slotWithId(
            UUID id,
            LocalTime startTime,
            LocalTime endTime
    ) {
        IndividualTraining training = slot(startTime, endTime);
        ReflectionTestUtils.setField(training, "id", id);
        return training;
    }

    private IndividualTraining pastSlot() {
        return new IndividualTraining(
                clubId,
                coachId,
                LocalDate.now().minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    private void lockedRowReturns(IndividualTraining training) {
        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.ofNullable(training));
    }

    private void saveReturnsArgument() {
        when(trainingRepository.save(any(IndividualTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void coachHasIndividualTrainings(
            IndividualTraining... trainings
    ) {
        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        futureDate,
                        ACTIVE
                )).thenReturn(List.of(trainings));
    }

    private GroupTraining coachGroupTraining(
            LocalTime startTime,
            LocalTime endTime
    ) {
        return new GroupTraining(
                clubId,
                coachId,
                futureDate,
                startTime,
                endTime,
                "BEGINNER"
        );
    }

    @Test
    void shouldCreateAvailableSlotSuccessfully() {

        saveReturnsArgument();

        IndividualTraining result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        assertEquals(
                IndividualTraining.TrainingStatus.available,
                result.getStatus()
        );
        assertNull(result.getPlayerId());
        assertEquals(clubId, result.getClubId());
        assertEquals(coachId, result.getCoachId());
        assertEquals(futureDate, result.getScheduledDate());
        assertEquals(LocalTime.of(10, 0), result.getStartTime());
        assertEquals(LocalTime.of(11, 0), result.getEndTime());

        verify(trainingRepository).save(any(IndividualTraining.class));
        verify(trainingActorLock).lockClub(clubId);
        verify(trainingActorLock).lockCoach(coachId);
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldRejectSlotInThePast() {

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        LocalDate.now().minusDays(1),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                )
        );

        assertEquals(
                "Training slot must be in the future",
                exception.getMessage()
        );

        verifyNoInteractions(trainingRepository);
    }

    @Test
    void shouldRejectInvalidTimeInterval() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0)
                )
        );

        assertEquals(
                "End time must be after start time",
                exception.getMessage()
        );

        verifyNoInteractions(trainingRepository);
    }

    @Test
    void shouldRejectOverlappingAvailableSlot() {

        coachHasIndividualTrainings(
                slot(LocalTime.of(10, 0), LocalTime.of(11, 0))
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(10, 30),
                        LocalTime.of(11, 30)
                )
        );

        assertEquals(
                "Coach already has an overlapping individual training slot",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectOverlappingBookedSlot() {

        IndividualTraining existing =
                slot(LocalTime.of(10, 0), LocalTime.of(11, 0));
        existing.book(playerId);

        coachHasIndividualTrainings(existing);

        assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(9, 30),
                        LocalTime.of(12, 0)
                )
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldAllowAdjacentSlots() {

        coachHasIndividualTrainings(
                slot(LocalTime.of(10, 0), LocalTime.of(11, 0))
        );
        saveReturnsArgument();

        IndividualTraining result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        assertEquals(LocalTime.of(11, 0), result.getStartTime());
        verify(trainingRepository).save(any(IndividualTraining.class));
    }

    @Test
    void shouldQueryOnlyAvailableAndBookedSlotsForCoachConflicts() {

        saveReturnsArgument();

        service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0)
        );

        verify(trainingRepository)
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        futureDate,
                        ACTIVE
                );
    }

    @Test
    void shouldRejectSlotOverlappingCoachGroupTraining() {

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        futureDate,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(
                coachGroupTraining(LocalTime.of(10, 0), LocalTime.of(11, 30))
        ));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0)
                )
        );

        assertEquals(
                "Coach has an overlapping group training",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldAllowSlotRightAfterCoachGroupTraining() {

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        futureDate,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(
                coachGroupTraining(LocalTime.of(10, 0), LocalTime.of(11, 30))
        ));
        saveReturnsArgument();

        IndividualTraining result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(11, 30),
                LocalTime.of(12, 30)
        );

        assertEquals(
                IndividualTraining.TrainingStatus.available,
                result.getStatus()
        );
    }

    @Test
    void shouldUpdateAvailableSlot() {

        IndividualTraining training = slotWithId(
                trainingId,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        lockedRowReturns(training);
        coachHasIndividualTrainings(training);
        saveReturnsArgument();

        IndividualTraining result = service.updateSlot(
                clubId,
                coachId,
                trainingId,
                futureDate,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30)
        );

        assertSame(training, result);
        assertEquals(LocalTime.of(10, 30), result.getStartTime());
        assertEquals(LocalTime.of(11, 30), result.getEndTime());
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                result.getStatus()
        );

        verify(trainingRepository).save(training);
        verify(trainingActorLock).lockClub(clubId);
        verify(trainingActorLock).lockCoach(coachId);
    }

    @Test
    void shouldRejectUpdateOverlappingAnotherSlot() {

        IndividualTraining training = slotWithId(
                trainingId,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        IndividualTraining other = slotWithId(
                UUID.randomUUID(),
                LocalTime.of(12, 0),
                LocalTime.of(13, 0)
        );

        lockedRowReturns(training);
        coachHasIndividualTrainings(training, other);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        futureDate,
                        LocalTime.of(11, 30),
                        LocalTime.of(12, 30)
                )
        );

        assertEquals(
                "Coach already has an overlapping individual training slot",
                exception.getMessage()
        );
        assertEquals(LocalTime.of(10, 0), training.getStartTime());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectUpdateOverlappingGroupTraining() {

        IndividualTraining training = slotWithId(
                trainingId,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        lockedRowReturns(training);

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        futureDate,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(
                coachGroupTraining(LocalTime.of(17, 0), LocalTime.of(18, 0))
        ));

        assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        futureDate,
                        LocalTime.of(17, 30),
                        LocalTime.of(18, 30)
                )
        );

        assertEquals(LocalTime.of(10, 0), training.getStartTime());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectUpdatingBookedSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertEquals(
                "Training slot has an active booking",
                exception.getMessage()
        );
        assertEquals(LocalTime.of(10, 0), training.getStartTime());
        assertEquals(playerId, training.getPlayerId());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectUpdatingCancelledSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.cancel();

        lockedRowReturns(training);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertEquals(
                "Only available training slots can be edited",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectUpdatingAnotherCoachsSlot() {

        lockedRowReturns(slot(LocalTime.of(10, 0), LocalTime.of(11, 0)));

        IndividualTrainingNotFoundException exception = assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.updateSlot(
                        clubId,
                        UUID.randomUUID(),
                        trainingId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertEquals("Training slot not found", exception.getMessage());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectUpdatingMissingSlot() {

        lockedRowReturns(null);

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );
    }

    @Test
    void shouldRejectUpdatingToPastTime() {

        lockedRowReturns(slot(LocalTime.of(10, 0), LocalTime.of(11, 0)));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        LocalDate.now().minusDays(1),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertEquals(
                "Training slot must be in the future",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectUpdatingWithInvalidInterval() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        trainingId,
                        futureDate,
                        LocalTime.of(15, 0),
                        LocalTime.of(14, 0)
                )
        );

        verifyNoInteractions(trainingRepository);
    }

    @Test
    void shouldBookAvailableSlotSuccessfully() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        lockedRowReturns(training);
        saveReturnsArgument();

        IndividualTraining result =
                service.bookSlot(clubId, trainingId, playerId);

        assertSame(training, result);
        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                result.getStatus()
        );
        assertEquals(playerId, result.getPlayerId());

        verify(trainingRepository).save(training);
        verify(trainingNotifier).individualBooked(training, playerId);

        var lockOrder = inOrder(trainingActorLock, trainingRepository);

        lockOrder.verify(trainingActorLock).lockClub(clubId);
        lockOrder.verify(trainingActorLock).lockPlayer(playerId);
        lockOrder.verify(trainingRepository)
                .findByIdAndClubIdForUpdate(trainingId, clubId);
    }

    @Test
    void shouldReturnNotFoundWhenBookingMissingSlot() {

        lockedRowReturns(null);

        IndividualTrainingNotFoundException exception = assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertEquals("Training slot not found", exception.getMessage());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldRejectBookingAlreadyBookedSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        UUID firstPlayer = UUID.randomUUID();
        training.book(firstPlayer);

        lockedRowReturns(training);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertEquals(
                "Training slot is not available",
                exception.getMessage()
        );
        assertEquals(firstPlayer, training.getPlayerId());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldRejectBookingCancelledSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.cancel();

        lockedRowReturns(training);

        assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertNull(training.getPlayerId());
    }

    @Test
    void shouldRejectBookingPastSlot() {

        lockedRowReturns(pastSlot());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertEquals(
                "Training slot has already started",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectOverlappingIndividualBookingOfPlayer() {

        IndividualTraining selected = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        IndividualTraining existing = new IndividualTraining(
                clubId,
                UUID.randomUUID(),
                futureDate,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30)
        );
        existing.book(playerId);

        lockedRowReturns(selected);

        when(trainingRepository
                .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                        clubId,
                        playerId,
                        futureDate,
                        IndividualTraining.TrainingStatus.booked
                )).thenReturn(List.of(existing));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertEquals(
                "Player already has an overlapping individual training",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                selected.getStatus()
        );
        assertNull(selected.getPlayerId());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldAllowBookingAdjacentIndividualTrainings() {

        IndividualTraining selected = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        IndividualTraining existing = new IndividualTraining(
                clubId,
                UUID.randomUUID(),
                futureDate,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );
        existing.book(playerId);

        lockedRowReturns(selected);
        saveReturnsArgument();

        when(trainingRepository
                .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                        clubId,
                        playerId,
                        futureDate,
                        IndividualTraining.TrainingStatus.booked
                )).thenReturn(List.of(existing));

        IndividualTraining result =
                service.bookSlot(clubId, trainingId, playerId);

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                result.getStatus()
        );
        assertEquals(playerId, result.getPlayerId());
    }

    @Test
    void shouldCancelBookingByPlayer() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);
        saveReturnsArgument();

        IndividualTraining result = service.cancelBooking(
                clubId,
                trainingId,
                playerId,
                false
        );

        assertSame(training, result);
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                result.getStatus()
        );
        assertNull(result.getPlayerId());

        verify(trainingRepository).save(training);
        verify(trainingNotifier)
                .individualCancelled(training, playerId, false);
        verify(trainingActorLock).lockClub(clubId);
        verify(trainingActorLock).lockPlayer(playerId);
    }

    @Test
    void shouldCancelBookingByCoachOfSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);
        saveReturnsArgument();

        IndividualTraining result = service.cancelBooking(
                clubId,
                trainingId,
                coachId,
                true
        );

        assertEquals(
                IndividualTraining.TrainingStatus.available,
                result.getStatus()
        );
        assertNull(result.getPlayerId());

        verify(trainingNotifier)
                .individualCancelled(training, playerId, true);
        verify(trainingActorLock).lockCoach(coachId);
    }

    @Test
    void shouldRejectCancellingBookingOfAnotherCoachsSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBooking(
                        clubId,
                        trainingId,
                        UUID.randomUUID(),
                        true
                )
        );

        assertEquals(playerId, training.getPlayerId());
        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldRejectCancellingAnotherPlayersBooking() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);

        IndividualTrainingNotFoundException exception = assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBooking(
                        clubId,
                        trainingId,
                        UUID.randomUUID(),
                        false
                )
        );

        assertEquals(
                "Active booking not found for this user",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                training.getStatus()
        );
        assertEquals(playerId, training.getPlayerId());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldRejectCoachIdentityUsedAsPlayer() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBooking(
                        clubId,
                        trainingId,
                        coachId,
                        false
                )
        );

        assertEquals(playerId, training.getPlayerId());
    }

    @Test
    void shouldRejectCancellingAvailableSlotBooking() {

        lockedRowReturns(slot(LocalTime.of(10, 0), LocalTime.of(11, 0)));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelBooking(
                        clubId,
                        trainingId,
                        playerId,
                        false
                )
        );

        assertEquals(
                "Training slot is not booked",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldReturnNotFoundWhenCancellingBookingOfMissingSlot() {

        lockedRowReturns(null);

        IndividualTrainingNotFoundException exception = assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBooking(
                        clubId,
                        trainingId,
                        playerId,
                        false
                )
        );

        assertEquals("Training slot not found", exception.getMessage());
    }

    @Test
    void shouldRejectCancellingStartedTraining() {

        IndividualTraining training = pastSlot();
        training.book(playerId);

        lockedRowReturns(training);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelBooking(
                        clubId,
                        trainingId,
                        playerId,
                        false
                )
        );

        assertEquals(
                "Training slot has already started",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                training.getStatus()
        );
        assertEquals(playerId, training.getPlayerId());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verify(trainingNotifier, never())
                .individualCancelled(any(), any(), anyBoolean());
    }

    // 21. Return all available slots for a selected date
    @Test
    void shouldReturnAvailableSlotsByDate() {

        IndividualTraining first = slot(
                LocalTime.of(9, 0),
                LocalTime.of(10, 0)
        );

        IndividualTraining second = slot(
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        when(trainingRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        futureDate,
                        IndividualTraining.TrainingStatus.available
                )).thenReturn(List.of(first, second));

        List<IndividualTraining> result =
                service.getAvailableSlotsByDate(clubId, futureDate);

        assertEquals(List.of(first, second), result);
    }

    @Test
    void shouldReturnAvailableSlotsForCoach() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        futureDate,
                        IndividualTraining.TrainingStatus.available
                )).thenReturn(List.of(training));

        List<IndividualTraining> result =
                service.getAvailableSlotsForCoach(
                        clubId,
                        coachId,
                        futureDate
                );

        assertEquals(List.of(training), result);
    }

    @Test
    void shouldReturnEmptyListWhenNoSlotsAvailable() {

        when(trainingRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        futureDate,
                        IndividualTraining.TrainingStatus.available
                )).thenReturn(List.of());

        assertTrue(
                service.getAvailableSlotsByDate(clubId, futureDate)
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectMissingParametersWhenFindingSlots() {

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsByDate(null, futureDate)
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsByDate(clubId, null)
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsForCoach(null, coachId, futureDate)
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsForCoach(clubId, null, futureDate)
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsForCoach(clubId, coachId, null)
        );

        verifyNoInteractions(trainingRepository);
    }

    @Test
    void shouldExcludePastAvailableSlots() {

        LocalDate pastDate = LocalDate.now().minusDays(1);

        when(trainingRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        pastDate,
                        IndividualTraining.TrainingStatus.available
                )).thenReturn(List.of(pastSlot()));

        assertTrue(
                service.getAvailableSlotsByDate(clubId, pastDate)
                        .isEmpty()
        );
    }

    @Test
    void shouldExcludePastSlotsForCoach() {

        LocalDate pastDate = LocalDate.now().minusDays(1);

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        pastDate,
                        IndividualTraining.TrainingStatus.available
                )).thenReturn(List.of(pastSlot()));

        assertTrue(
                service.getAvailableSlotsForCoach(clubId, coachId, pastDate)
                        .isEmpty()
        );
    }

    @Test
    void shouldSoftDeleteAvailableSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        lockedRowReturns(training);
        saveReturnsArgument();

        IndividualTraining result =
                service.cancelSlot(clubId, coachId, trainingId);

        assertSame(training, result);
        assertEquals(
                IndividualTraining.TrainingStatus.cancelled,
                result.getStatus()
        );

        verify(trainingRepository).save(training);
        verify(trainingRepository, never()).delete(any());
        verify(trainingRepository, never()).deleteById(any());
    }

    @Test
    void shouldRejectDeletingAnotherCoachsSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        lockedRowReturns(training);

        IndividualTrainingNotFoundException exception = assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelSlot(
                        clubId,
                        UUID.randomUUID(),
                        trainingId
                )
        );

        assertEquals("Training slot not found", exception.getMessage());
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                training.getStatus()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectDeletingBookedSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.book(playerId);

        lockedRowReturns(training);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelSlot(clubId, coachId, trainingId)
        );

        assertEquals(
                "Only available training slots can be cancelled",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                training.getStatus()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectDeletingAlreadyCancelledSlot() {

        IndividualTraining training = slot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        training.cancel();

        lockedRowReturns(training);

        assertThrows(
                IllegalStateException.class,
                () -> service.cancelSlot(clubId, coachId, trainingId)
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldRejectDeletingPastSlot() {

        IndividualTraining training = pastSlot();

        lockedRowReturns(training);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelSlot(clubId, coachId, trainingId)
        );

        assertEquals(
                "Training slot has already started",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                training.getStatus()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldReturnNotFoundWhenDeletingMissingSlot() {

        lockedRowReturns(null);

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelSlot(clubId, coachId, trainingId)
        );
    }
}
