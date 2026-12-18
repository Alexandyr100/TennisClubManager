package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;

@ExtendWith(MockitoExtension.class)
class IndividualTrainingPlayerGroupConflictTest {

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

    @Test
    void shouldRejectBookingWithOverlappingGroupTraining() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();
        UUID groupTrainingId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        GroupTraining groupTraining = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        GroupEnrollment enrollment = new GroupEnrollment(
                groupTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId,
                clubId
        )).thenReturn(Optional.of(slot));

        when(groupEnrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(enrollment));

        when(groupTrainingRepository.findByIdAndClubId(
                groupTrainingId,
                clubId
        )).thenReturn(Optional.of(groupTraining));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(
                        clubId,
                        slotId,
                        playerId
                )
        );

        assertEquals(
                "Player already has an overlapping group training",
                exception.getMessage()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );

        verify(reservationRepository, never())
                .save(any(IndividualTrainingReservation.class));

        verify(slotRepository, never())
                .save(any(IndividualTrainingSlot.class));
    }

    @Test
    void shouldAllowBookingAfterGroupTraining() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();
        UUID groupTrainingId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 30),
                LocalTime.of(12, 30)
        );

        GroupTraining groupTraining = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        GroupEnrollment enrollment = new GroupEnrollment(
                groupTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId,
                clubId
        )).thenReturn(Optional.of(slot));

        when(groupEnrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(enrollment));

        when(groupTrainingRepository.findByIdAndClubId(
                groupTrainingId,
                clubId
        )).thenReturn(Optional.of(groupTraining));

        when(reservationRepository.save(
                any(IndividualTrainingReservation.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTrainingReservation result = service.bookSlot(
                clubId,
                slotId,
                playerId
        );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                result.getStatus()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verify(reservationRepository)
                .save(any(IndividualTrainingReservation.class));
    }

    @Test
    void shouldAllowBookingWhenPlayerIsOnlyReserve() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId,
                clubId
        )).thenReturn(Optional.of(slot));

        when(groupEnrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of());

        when(reservationRepository.save(
                any(IndividualTrainingReservation.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTrainingReservation result = service.bookSlot(
                clubId,
                slotId,
                playerId
        );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                result.getStatus()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );

        verifyNoInteractions(groupTrainingRepository);

        var lockOrder = inOrder(
                trainingActorLock,
                slotRepository
        );

        lockOrder.verify(trainingActorLock)
                .lockClub(clubId);

        lockOrder.verify(trainingActorLock)
                .lockPlayer(playerId);

        lockOrder.verify(slotRepository)
                .findByIdAndClubIdForUpdate(
                        slotId,
                        clubId
                );
    }

    @Test
    void shouldAllowBookingWhenGroupTrainingIsCancelled() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();
        UUID groupTrainingId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        GroupTraining groupTraining = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        groupTraining.cancel();

        GroupEnrollment enrollment = new GroupEnrollment(
                groupTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(slotRepository.findByIdAndClubIdForUpdate(
                slotId,
                clubId
        )).thenReturn(Optional.of(slot));

        when(groupEnrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(enrollment));

        when(groupTrainingRepository.findByIdAndClubId(
                groupTrainingId,
                clubId
        )).thenReturn(Optional.of(groupTraining));

        when(reservationRepository.save(
                any(IndividualTrainingReservation.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTrainingReservation result = service.bookSlot(
                clubId,
                slotId,
                playerId
        );

        assertNotNull(result);

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                result.getStatus()
        );

        verify(reservationRepository)
                .save(any(IndividualTrainingReservation.class));
    }
}

