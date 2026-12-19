package com.tennisclub.tennis_club_manager.training.group;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tennisclub.tennis_club_manager.training.individual.IndividualTraining;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;

import com.tennisclub.tennis_club_manager.User;
import com.tennisclub.tennis_club_manager.UserRepo;
import com.tennisclub.tennis_club_manager.Role;

@ExtendWith(MockitoExtension.class)
class GroupTrainingUpdatePlayerConflictTest {

    @Mock
    private GroupTrainingRepository trainingRepository;

    @Mock
    private GroupEnrollmentRepository enrollmentRepository;

    @Mock
    private IndividualTrainingRepository individualTrainingRepository;

    @Mock
    private TrainingActorLock trainingActorLock;

    @Mock
    private TrainingNotifier trainingNotifier;

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private GroupTrainingService service;

    private UUID clubId;
    private UUID coachId;
    private UUID trainingId;
    private UUID playerId;

    private LocalDate futureDate;
    private GroupTraining training;

    @BeforeEach
    void setUp() {

        clubId = UUID.randomUUID();
        coachId = UUID.randomUUID();
        trainingId = UUID.randomUUID();
        playerId = UUID.randomUUID();

        futureDate = LocalDate.now().plusDays(30);

        training = new GroupTraining(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                "BEGINNER"
        );

        User coach = User.builder()
                .role(Role.coach)
                .build();

        lenient().when(userRepo.findByIdAndClubId(
                coachId,
                clubId
        )).thenReturn(Optional.of(coach));

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.of(training));

    }

    @Test
    void shouldRejectUpdateWhenPlayerHasOverlappingGroupTraining() {

        UUID otherTrainingId = UUID.randomUUID();

        GroupEnrollment mainEnrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment otherEnrollment = new GroupEnrollment(
                otherTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupTraining otherTraining = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                futureDate,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "BEGINNER"
        );

        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                trainingId,
                Set.of(GroupEnrollment.EnrollmentStatus.main)
        )).thenReturn(List.of(mainEnrollment));

        when(enrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(mainEnrollment, otherEnrollment));

        when(trainingRepository.findByIdAndClubId(
                otherTrainingId,
                clubId
        )).thenReturn(Optional.of(otherTraining));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateGroupTraining(
                        clubId,
                        trainingId,
                        coachId,
                        futureDate,
                        LocalTime.of(11, 30),
                        LocalTime.of(12, 30),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Enrolled player has an overlapping group training",
                exception.getMessage()
        );

        // Original time must remain unchanged
        assertEquals(
                LocalTime.of(9, 0),
                training.getStartTime()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectUpdateWhenPlayerHasOverlappingIndividualTraining() {

        GroupEnrollment mainEnrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        IndividualTraining slot = new IndividualTraining(
                clubId,
                UUID.randomUUID(),
                futureDate,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        slot.book(playerId);

        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                trainingId,
                Set.of(GroupEnrollment.EnrollmentStatus.main)
        )).thenReturn(List.of(mainEnrollment));

        when(individualTrainingRepository
                .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                        clubId,
                        playerId,
                        futureDate,
                        IndividualTraining.TrainingStatus.booked
                )).thenReturn(List.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateGroupTraining(
                        clubId,
                        trainingId,
                        coachId,
                        futureDate,
                        LocalTime.of(11, 30),
                        LocalTime.of(12, 30),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Enrolled player has an overlapping individual training",
                exception.getMessage()
        );

        assertEquals(
                LocalTime.of(9, 0),
                training.getStartTime()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldAllowUpdateWhenPlayersHaveNoConflicts() {

        GroupEnrollment mainEnrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                trainingId,
                Set.of(GroupEnrollment.EnrollmentStatus.main)
        )).thenReturn(List.of(mainEnrollment));

        when(trainingRepository.save(training))
                .thenReturn(training);

        GroupTraining result = service.updateGroupTraining(
                clubId,
                trainingId,
                coachId,
                futureDate,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "BEGINNER"
        );

        assertNotNull(result);

        assertEquals(
                LocalTime.of(11, 0),
                result.getStartTime()
        );

        assertEquals(
                LocalTime.of(12, 0),
                result.getEndTime()
        );

        verify(trainingRepository).save(training);
    }

    @Test
    void shouldAllowChangingOnlyTrainingLevelWithoutCheckingPlayers() {

        when(trainingRepository.save(training))
                .thenReturn(training);

        GroupTraining result = service.updateGroupTraining(
                clubId,
                trainingId,
                coachId,
                futureDate,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                "INTERMEDIATE"
        );

        assertNotNull(result);
        assertSame(training, result);

        assertEquals(
                futureDate,
                result.getScheduledDate()
        );

        assertEquals(
                LocalTime.of(9, 0),
                result.getStartTime()
        );

        assertEquals(
                LocalTime.of(10, 0),
                result.getEndTime()
        );

        verifyNoInteractions(enrollmentRepository);

        verify(individualTrainingRepository, never())
                .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                        any(),
                        any(),
                        any(),
                        any()
                );

        verify(trainingRepository).save(training);
    }
}
