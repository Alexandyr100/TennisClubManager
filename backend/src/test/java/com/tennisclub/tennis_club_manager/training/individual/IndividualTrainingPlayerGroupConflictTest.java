package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.BeforeEach;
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
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;

@ExtendWith(MockitoExtension.class)
class IndividualTrainingPlayerGroupConflictTest {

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
    private final UUID playerId = UUID.randomUUID();
    private final UUID trainingId = UUID.randomUUID();
    private final UUID groupTrainingId = UUID.randomUUID();

    private final LocalDate date = LocalDate.now().plusDays(30);

    private IndividualTraining slot;

    @BeforeEach
    void setUp() {
        slot = new IndividualTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.of(slot));
    }

    private GroupTraining groupTraining(
            LocalTime startTime,
            LocalTime endTime
    ) {
        return new GroupTraining(
                clubId,
                UUID.randomUUID(),
                date,
                startTime,
                endTime,
                "BEGINNER"
        );
    }

    private void playerEnrolled(
            GroupEnrollment.EnrollmentStatus status,
            GroupTraining groupTraining
    ) {
        GroupEnrollment enrollment = new GroupEnrollment(
                groupTrainingId,
                playerId,
                status,
                status == GroupEnrollment.EnrollmentStatus.reserve
                        ? 1
                        : null
        );

        when(groupEnrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                status
        )).thenReturn(List.of(enrollment));

        when(groupTrainingRepository.findByIdAndClubId(
                groupTrainingId,
                clubId
        )).thenReturn(Optional.of(groupTraining));
    }

    @Test
    void shouldRejectBookingWhenPlayerIsMainInOverlappingGroupTraining() {

        playerEnrolled(
                GroupEnrollment.EnrollmentStatus.main,
                groupTraining(LocalTime.of(10, 0), LocalTime.of(11, 30))
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertEquals(
                "Player already has an overlapping group training",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                slot.getStatus()
        );
        assertNull(slot.getPlayerId());

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
        verifyNoInteractions(trainingNotifier);
    }

    @Test
    void shouldRejectBookingWhenPlayerIsReserveInOverlappingGroupTraining() {

        when(groupEnrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of());

        playerEnrolled(
                GroupEnrollment.EnrollmentStatus.reserve,
                groupTraining(LocalTime.of(10, 0), LocalTime.of(11, 30))
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.bookSlot(clubId, trainingId, playerId)
        );

        assertEquals(
                "Player already has an overlapping group training",
                exception.getMessage()
        );
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                slot.getStatus()
        );

        verify(trainingRepository, never())
                .save(any(IndividualTraining.class));
    }

    @Test
    void shouldAllowBookingAfterGroupTraining() {

        playerEnrolled(
                GroupEnrollment.EnrollmentStatus.main,
                groupTraining(LocalTime.of(10, 0), LocalTime.of(11, 0))
        );

        when(trainingRepository.save(any(IndividualTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTraining result =
                service.bookSlot(clubId, trainingId, playerId);

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                result.getStatus()
        );
        assertEquals(playerId, result.getPlayerId());
    }

    @Test
    void shouldAllowBookingWhenGroupTrainingIsCancelled() {

        GroupTraining cancelled =
                groupTraining(LocalTime.of(10, 0), LocalTime.of(11, 30));
        cancelled.cancel();

        playerEnrolled(GroupEnrollment.EnrollmentStatus.main, cancelled);

        when(trainingRepository.save(any(IndividualTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTraining result =
                service.bookSlot(clubId, trainingId, playerId);

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                result.getStatus()
        );
    }

    @Test
    void shouldIgnoreCancelledEnrollmentsAndLockInOrder() {

        when(trainingRepository.save(any(IndividualTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IndividualTraining result =
                service.bookSlot(clubId, trainingId, playerId);

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                result.getStatus()
        );

        verify(groupEnrollmentRepository).findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        );
        verify(groupEnrollmentRepository).findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.reserve
        );
        verify(groupEnrollmentRepository, never()).findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.cancelled
        );
        verifyNoInteractions(groupTrainingRepository);

        var lockOrder = inOrder(
                trainingActorLock,
                trainingRepository
        );

        lockOrder.verify(trainingActorLock).lockClub(clubId);
        lockOrder.verify(trainingActorLock).lockPlayer(playerId);
        lockOrder.verify(trainingRepository)
                .findByIdAndClubIdForUpdate(trainingId, clubId);
    }
}
