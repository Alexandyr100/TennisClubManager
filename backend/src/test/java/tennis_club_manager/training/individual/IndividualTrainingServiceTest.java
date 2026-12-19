
package tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.util.Optional;

import tennis_club_manager.training.group.GroupTrainingRepository;
import tennis_club_manager.training.group.GroupTraining;
import tennis_club_manager.training.group.GroupEnrollmentRepository;

import tennis_club_manager.training.TrainingActorLock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class IndividualTrainingServiceTest {

    @Mock
    private IndividualTrainingSlotRepository slotRepository;

    @Mock
    private IndividualTrainingReservationRepository reservationRepository;

    @Mock
    private GroupTrainingRepository groupTrainingRepository;

    @Mock
    private GroupEnrollmentRepository groupEnrollmentRepository;

    @Mock
    private TrainingActorLock trainingActorLock;

    @InjectMocks
    private IndividualTrainingService service;

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();

    private final LocalDate futureDate =
            LocalDate.now().plusDays(30);

    private IndividualTrainingSlot createExistingSlot(
            LocalTime startTime,
            LocalTime endTime
    ) {
        return new IndividualTrainingSlot(
                clubId,
                coachId,
                futureDate,
                startTime,
                endTime
        );
    }

    @Test
    void shouldCreateAvailableSlotSuccessfully() {

        when(slotRepository.save(
                any(IndividualTrainingSlot.class)
        )).thenAnswer(
                invocation -> invocation.getArgument(0)
        );

        IndividualTrainingSlot result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                result.getStatus()
        );

        assertEquals(clubId, result.getClubId());
        assertEquals(coachId, result.getCoachId());
        assertEquals(futureDate, result.getScheduledDate());

        assertEquals(
                LocalTime.of(10, 0),
                result.getStartTime()
        );

        assertEquals(
                LocalTime.of(11, 0),
                result.getEndTime()
        );

        verify(slotRepository).save(
                any(IndividualTrainingSlot.class)
        );

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectSlotInThePast() {

        LocalDate pastDate =
                LocalDate.now().minusDays(1);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        pastDate,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                )
        );

        assertEquals(
                "Training slot must be in the future",
                exception.getMessage()
        );

        verifyNoInteractions(slotRepository);
        verifyNoInteractions(reservationRepository);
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

        verifyNoInteractions(slotRepository);
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectOverlappingAvailableSlots() {

        IndividualTrainingSlot existing =
                createExistingSlot(
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        futureDate,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                )).thenReturn(List.of(existing));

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

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectOverlappingBookedSlots() {

        IndividualTrainingSlot existing =
                createExistingSlot(
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        existing.book();

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        futureDate,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                )).thenReturn(List.of(existing));

        assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(10, 30),
                        LocalTime.of(12, 0)
                )
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldAllowAdjacentTrainingSlots() {

        IndividualTrainingSlot existing =
                createExistingSlot(
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        futureDate,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                )).thenReturn(List.of(existing));

        when(slotRepository.save(
                any(IndividualTrainingSlot.class)
        )).thenAnswer(
                invocation -> invocation.getArgument(0)
        );

        IndividualTrainingSlot result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        assertNotNull(result);

        assertEquals(
                LocalTime.of(11, 0),
                result.getStartTime()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                result.getStatus()
        );

        verify(slotRepository).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldExcludeCancelledSlotsFromConflictQuery() {

        when(slotRepository.save(
                any(IndividualTrainingSlot.class)
        )).thenAnswer(
                invocation -> invocation.getArgument(0)
        );

        IndividualTrainingSlot result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0)
        );

        assertNotNull(result);

        verify(slotRepository)
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        futureDate,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                );

        verify(slotRepository).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldBookAvailableSlotSuccessfully() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository.save(
                any(IndividualTrainingReservation.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTrainingReservation result =
                service.bookSlot(clubId, slotId, playerId);

        assertNotNull(result);
        assertEquals(slotId, result.getSlotId());
        assertEquals(playerId, result.getPlayerId());

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                result.getStatus()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verify(slotRepository).save(slot);

        verify(reservationRepository).save(
                any(IndividualTrainingReservation.class)
        );
    }

    @Test
    void shouldRejectBookingNonExistingSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.bookSlot(
                        clubId, slotId, playerId
                )
        );

        assertEquals(
                "Training slot not found",
                exception.getMessage()
        );

        verifyNoInteractions(reservationRepository);
        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectBookingAlreadyBookedSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(
                        clubId, slotId, playerId
                )
        );

        assertEquals(
                "Training slot is not available",
                exception.getMessage()
        );

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectBookingCancelledSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.cancel();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(
                        clubId, slotId, playerId
                )
        );

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectBookingPastSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().minusDays(1),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(
                        clubId, slotId, playerId
                )
        );

        assertEquals(
                "Training slot has already started",
                exception.getMessage()
        );

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectSlotWithActiveReservation() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository.existsBySlotIdAndStatus(
                slotId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(true);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(
                        clubId, slotId, playerId
                )
        );

        assertEquals(
                "Training slot already has an active reservation",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verify(reservationRepository, never()).save(
                any(IndividualTrainingReservation.class)
        );
    }

    @Test
    void shouldRejectOverlappingIndividualTraining() {

        UUID slotId = UUID.randomUUID();
        UUID existingSlotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot selectedSlot =
                createExistingSlot(
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingSlot existingSlot =
                createExistingSlot(
                        LocalTime.of(10, 30),
                        LocalTime.of(11, 30)
                );

        IndividualTrainingReservation existingReservation =
                new IndividualTrainingReservation(
                        existingSlotId,
                        playerId
                );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(selectedSlot));

        when(reservationRepository.findByPlayerIdAndStatus(
                playerId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(List.of(existingReservation));

        when(slotRepository.findById(existingSlotId))
                .thenReturn(Optional.of(existingSlot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(
                        clubId, slotId, playerId
                )
        );

        assertEquals(
                "Player already has an overlapping individual training",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                selectedSlot.getStatus()
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );

        verify(reservationRepository, never()).save(
                any(IndividualTrainingReservation.class)
        );
    }

    @Test
    void shouldAllowBookingAdjacentIndividualTrainings() {

        UUID slotId = UUID.randomUUID();
        UUID existingSlotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot selectedSlot =
                createExistingSlot(
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingSlot existingSlot =
                createExistingSlot(
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0)
                );

        IndividualTrainingReservation existingReservation =
                new IndividualTrainingReservation(
                        existingSlotId,
                        playerId
                );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(selectedSlot));

        when(reservationRepository.findByPlayerIdAndStatus(
                playerId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(List.of(existingReservation));

        when(slotRepository.findById(existingSlotId))
                .thenReturn(Optional.of(existingSlot));

        when(reservationRepository.save(
                any(IndividualTrainingReservation.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTrainingReservation result =
                service.bookSlot(clubId, slotId, playerId);

        assertNotNull(result);

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                result.getStatus()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                selectedSlot.getStatus()
        );

        verify(slotRepository).save(selectedSlot);

        verify(reservationRepository).save(
                any(IndividualTrainingReservation.class)
        );
    }

    @Test
    void shouldCancelReservationSuccessfully() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        playerId
                );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository
                .findBySlotIdAndPlayerIdAndStatus(
                        slotId,
                        playerId,
                        IndividualTrainingReservation.ReservationStatus.booked
                )).thenReturn(Optional.of(reservation));

        IndividualTrainingReservation result =
                service.cancelReservation(
                        clubId,
                        slotId,
                        playerId
                );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                result.getStatus()
        );

        assertNotNull(result.getCancelledAt());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verify(reservationRepository).save(reservation);
        verify(slotRepository).save(slot);
    }

    @Test
    void shouldRejectCancellingNonExistingSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.cancelReservation(
                        clubId,
                        slotId,
                        playerId
                )
        );

        assertEquals(
                "Training slot not found",
                exception.getMessage()
        );

        verifyNoInteractions(reservationRepository);

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectCancellingAvailableSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelReservation(
                        clubId,
                        slotId,
                        playerId
                )
        );

        assertEquals(
                "Training slot is not booked",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectCancellingAnotherPlayersReservation() {

        UUID slotId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID anotherPlayerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository
                .findBySlotIdAndPlayerIdAndStatus(
                        slotId,
                        anotherPlayerId,
                        IndividualTrainingReservation.ReservationStatus.booked
                )).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.cancelReservation(
                        clubId,
                        slotId,
                        anotherPlayerId
                )
        );

        assertEquals(
                "Active reservation not found for this player",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verify(reservationRepository, never()).save(
                any(IndividualTrainingReservation.class)
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectCancellingStartedTraining() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().minusDays(1),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        playerId
                );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository
                .findBySlotIdAndPlayerIdAndStatus(
                        slotId,
                        playerId,
                        IndividualTrainingReservation.ReservationStatus.booked
                )).thenReturn(Optional.of(reservation));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelReservation(
                        clubId,
                        slotId,
                        playerId
                )
        );

        assertEquals(
                "Training slot has already started",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                reservation.getStatus()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verify(reservationRepository, never()).save(
                any(IndividualTrainingReservation.class)
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }


    // 21. Return all available slots for a selected date
    @Test
    void shouldReturnAvailableSlotsByDate() {

        IndividualTrainingSlot first = createExistingSlot(
                LocalTime.of(9, 0),
                LocalTime.of(10, 0)
        );

        IndividualTrainingSlot second = createExistingSlot(
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        when(slotRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                )).thenReturn(List.of(first, second));

        List<IndividualTrainingSlot> result =
                service.getAvailableSlotsByDate(
                        clubId,
                        futureDate
                );

        assertEquals(2, result.size());

        assertEquals(
                LocalTime.of(9, 0),
                result.get(0).getStartTime()
        );

        assertEquals(
                LocalTime.of(11, 0),
                result.get(1).getStartTime()
        );

        verify(slotRepository)
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                );
    }

    @Test
    void shouldReturnAvailableSlotsForCoach() {

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                )).thenReturn(List.of(slot));

        List<IndividualTrainingSlot> result =
                service.getAvailableSlotsForCoach(
                        clubId,
                        coachId,
                        futureDate
                );

        assertEquals(1, result.size());

        assertEquals(
                coachId,
                result.get(0).getCoachId()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                result.get(0).getStatus()
        );

        verify(slotRepository)
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                );
    }

    @Test
    void shouldReturnEmptyListWhenNoSlotsAvailable() {

        when(slotRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                )).thenReturn(List.of());

        List<IndividualTrainingSlot> result =
                service.getAvailableSlotsByDate(
                        clubId,
                        futureDate
                );

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(slotRepository)
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                );
    }

    @Test
    void shouldUseCorrectClubIdWhenFindingSlots() {

        UUID anotherClubId = UUID.randomUUID();

        when(slotRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        anotherClubId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                )).thenReturn(List.of());

        service.getAvailableSlotsByDate(
                anotherClubId,
                futureDate
        );

        verify(slotRepository)
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        anotherClubId,
                        futureDate,
                        IndividualTrainingSlot.SlotStatus.available
                );

        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectMissingParametersWhenFindingSlots() {

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsByDate(
                        null,
                        futureDate
                )
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsByDate(
                        clubId,
                        null
                )
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsForCoach(
                        null,
                        coachId,
                        futureDate
                )
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsForCoach(
                        clubId,
                        null,
                        futureDate
                )
        );

        assertThrows(NullPointerException.class, () ->
                service.getAvailableSlotsForCoach(
                        clubId,
                        coachId,
                        null
                )
        );

        verifyNoInteractions(
                slotRepository,
                reservationRepository
        );
    }

    @Test
    void shouldExcludePastAvailableSlots() {

        LocalDate pastDate = LocalDate.now().minusDays(1);

        IndividualTrainingSlot pastSlot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        pastDate,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        when(slotRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        pastDate,
                        IndividualTrainingSlot.SlotStatus.available
                )).thenReturn(List.of(pastSlot));

        List<IndividualTrainingSlot> result =
                service.getAvailableSlotsByDate(
                        clubId,
                        pastDate
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludePastSlotsForCoach() {

        LocalDate pastDate = LocalDate.now().minusDays(1);

        IndividualTrainingSlot pastSlot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        pastDate,
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0)
                );

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        pastDate,
                        IndividualTrainingSlot.SlotStatus.available
                )).thenReturn(List.of(pastSlot));

        List<IndividualTrainingSlot> result =
                service.getAvailableSlotsForCoach(
                        clubId,
                        coachId,
                        pastDate
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldCancelAvailableSlotSuccessfully() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slotRepository.save(slot))
                .thenReturn(slot);

        IndividualTrainingSlot result = service.cancelSlot(
                clubId,
                coachId,
                slotId
        );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                result.getStatus()
        );

        assertSame(slot, result);

        verify(slotRepository).save(slot);
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void shouldRejectCancellingAnotherCoachsSlot() {

        UUID slotId = UUID.randomUUID();
        UUID anotherCoachId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        IndividualTrainingNotFoundException exception =
                assertThrows(
                        IndividualTrainingNotFoundException.class,
                        () -> service.cancelSlot(
                                clubId,
                                anotherCoachId,
                                slotId
                        )
                );

        assertEquals(
                "Training slot not found",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectCancellingBookedSlot() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelSlot(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                "Only available training slots can be cancelled",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectCancellingAlreadyCancelledSlot() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = createExistingSlot(
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.cancel();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.cancelSlot(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                slot.getStatus()
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectCancellingPastSlot() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                LocalDate.now().minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelSlot(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                "Training slot has already started",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verify(slotRepository, never()).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectIndividualSlotOverlappingGroupTraining() {

        GroupTraining groupTraining = mock(GroupTraining.class);

        when(groupTraining.getStartTime())
                .thenReturn(LocalTime.of(10, 0));

        when(groupTraining.getEndTime())
                .thenReturn(LocalTime.of(11, 30));

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        futureDate,
                        GroupTraining.TrainingStatus.scheduled
                ))
                .thenReturn(List.of(groupTraining));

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

        verify(slotRepository, never())
                .save(any(IndividualTrainingSlot.class));
    }

    @Test
    void shouldAllowIndividualSlotAfterGroupTraining() {

        GroupTraining groupTraining = mock(GroupTraining.class);

        when(groupTraining.getEndTime())
                .thenReturn(LocalTime.of(11, 30));

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        futureDate,
                        GroupTraining.TrainingStatus.scheduled
                ))
                .thenReturn(List.of(groupTraining));

        when(slotRepository.save(
                any(IndividualTrainingSlot.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTrainingSlot result = service.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(11, 30),
                LocalTime.of(12, 30)
        );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                result.getStatus()
        );

        verify(slotRepository).save(
                any(IndividualTrainingSlot.class)
        );
    }

    @Test
    void shouldRejectIndividualSlotInsideGroupTraining() {

        GroupTraining groupTraining = mock(GroupTraining.class);

        when(groupTraining.getStartTime())
                .thenReturn(LocalTime.of(10, 0));

        when(groupTraining.getEndTime())
                .thenReturn(LocalTime.of(12, 0));

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        futureDate,
                        GroupTraining.TrainingStatus.scheduled
                ))
                .thenReturn(List.of(groupTraining));

        assertThrows(
                IllegalStateException.class,
                () -> service.createSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(10, 30),
                        LocalTime.of(11, 30)
                )
        );

        verify(slotRepository, never())
                .save(any(IndividualTrainingSlot.class));
    }

    private IndividualTrainingSlot createSlotForUpdate(UUID slotId) {

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        ReflectionTestUtils.setField(slot, "id", slotId);

        return slot;
    }

    @Test
    void updateSlot_shouldUpdateAvailableSlotSuccessfully() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        LocalDate newDate = futureDate.plusDays(2);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slotRepository.save(slot)).thenReturn(slot);

        IndividualTrainingSlot result = service.updateSlot(
                clubId,
                coachId,
                slotId,
                newDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0)
        );

        assertEquals(slotId, result.getId());
        assertEquals(newDate, result.getScheduledDate());
        assertEquals(LocalTime.of(14, 0), result.getStartTime());
        assertEquals(LocalTime.of(15, 0), result.getEndTime());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                result.getStatus()
        );

        verify(trainingActorLock).lockClub(clubId);
        verify(trainingActorLock).lockCoach(coachId);
        verify(slotRepository).save(slot);
    }

    @Test
    void updateSlot_shouldNotConflictWithItself() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        eq(clubId),
                        eq(coachId),
                        eq(futureDate),
                        any()
                )).thenReturn(List.of(slot));

        when(slotRepository.save(slot)).thenReturn(slot);

        IndividualTrainingSlot result = service.updateSlot(
                clubId,
                coachId,
                slotId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(12, 0)
        );

        assertEquals(LocalTime.of(12, 0), result.getEndTime());

        verify(slotRepository).save(slot);
    }

    @Test
    void updateSlot_shouldRejectSlotFromAnotherCoach() {

        UUID slotId = UUID.randomUUID();
        UUID anotherCoachId = UUID.randomUUID();

        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.updateSlot(
                        clubId,
                        anotherCoachId,
                        slotId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void updateSlot_shouldRejectSlotFromAnotherClub() {

        UUID slotId = UUID.randomUUID();
        UUID anotherClubId = UUID.randomUUID();

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.updateSlot(
                        anotherClubId,
                        coachId,
                        slotId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        verify(slotRepository).findByIdAndClubIdForUpdate(
                slotId,
                anotherClubId
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void updateSlot_shouldRejectBookedSlot() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        verify(slotRepository, never()).save(any());
    }


    @Test
    void updateSlot_shouldRejectCancelledSlot() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        slot.cancel();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void updateSlot_shouldRejectOverlappingIndividualTraining() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        IndividualTrainingSlot existingSlot =
                createExistingSlot(
                        LocalTime.of(13, 0),
                        LocalTime.of(14, 0)
                );

        ReflectionTestUtils.setField(
                existingSlot,
                "id",
                UUID.randomUUID()
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        eq(clubId),
                        eq(coachId),
                        eq(futureDate),
                        any()
                )).thenReturn(List.of(existingSlot));

        assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        futureDate,
                        LocalTime.of(13, 30),
                        LocalTime.of(14, 30)
                )
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void updateSlot_shouldRejectOverlappingGroupTraining() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        GroupTraining groupTraining = new GroupTraining(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0),
                "Intermediate"
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        eq(clubId),
                        eq(coachId),
                        eq(futureDate),
                        eq(GroupTraining.TrainingStatus.scheduled)
                )).thenReturn(List.of(groupTraining));

        assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        futureDate,
                        LocalTime.of(14, 30),
                        LocalTime.of(15, 30)
                )
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void updateSlot_shouldRejectInvalidTimeRange() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        futureDate,
                        LocalTime.of(16, 0),
                        LocalTime.of(15, 0)
                )
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void updateSlot_shouldRejectPastDate() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        LocalDate.now().minusDays(2),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancelBookedSlotByCoach_shouldCancelSuccessfully() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingSlot slot = createSlotForUpdate(slotId);
        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository.findBySlotIdAndStatus(
                slotId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(Optional.of(reservation));

        when(slotRepository.save(slot)).thenReturn(slot);

        IndividualTrainingSlot result =
                service.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                result.getStatus()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                reservation.getStatus()
        );

        assertNotNull(reservation.getCancelledAt());
        assertEquals(slotId, result.getId());

        verify(trainingActorLock).lockClub(clubId);
        verify(trainingActorLock).lockCoach(coachId);

        verify(reservationRepository).save(reservation);
        verify(slotRepository).save(slot);
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectMissingSlot() {

        UUID slotId = UUID.randomUUID();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.empty());

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        );

        verifyNoInteractions(reservationRepository);
        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectAnotherCoach() {

        UUID slotId = UUID.randomUUID();
        UUID anotherCoachId = UUID.randomUUID();

        IndividualTrainingSlot slot = createSlotForUpdate(slotId);
        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBookedSlotByCoach(
                        clubId,
                        anotherCoachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verifyNoInteractions(reservationRepository);
        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectAvailableSlot() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verifyNoInteractions(reservationRepository);
        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectAlreadyCancelledSlot() {

        UUID slotId = UUID.randomUUID();
        IndividualTrainingSlot slot = createSlotForUpdate(slotId);

        slot.cancel();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                slot.getStatus()
        );

        verifyNoInteractions(reservationRepository);
        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectPastTraining() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().minusDays(2),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        ReflectionTestUtils.setField(slot, "id", slotId);
        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        assertThrows(
                IllegalStateException.class,
                () -> service.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verifyNoInteractions(reservationRepository);
        verify(slotRepository, never()).save(any());
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectMissingActiveReservation() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = createSlotForUpdate(slotId);
        slot.book();

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(reservationRepository.findBySlotIdAndStatus(
                slotId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(Optional.empty());

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> service.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verify(reservationRepository, never()).save(any());
        verify(slotRepository, never()).save(any());
    }

}
