package com.tennisclub.tennis_club_manager.training.group;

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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;

import com.tennisclub.tennis_club_manager.User;
import com.tennisclub.tennis_club_manager.UserRepo;
import com.tennisclub.tennis_club_manager.Role;

import org.junit.jupiter.api.BeforeEach;

@ExtendWith(MockitoExtension.class)
class GroupTrainingIndividualConflictTest {

    private static final List<IndividualTraining.TrainingStatus>
            ACTIVE = List.of(
            IndividualTraining.TrainingStatus.available,
            IndividualTraining.TrainingStatus.booked
    );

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

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final LocalDate date = LocalDate.now().plusDays(30);

    @BeforeEach
    void setupValidCoach() {
        User coach = User.builder()
                .role(Role.coach)
                .build();

        lenient().when(userRepo.findByIdAndClubId(
                any(UUID.class),
                any(UUID.class)
        )).thenReturn(Optional.of(coach));
    }

    private IndividualTraining individualSlot(
            LocalTime startTime,
            LocalTime endTime
    ) {
        return new IndividualTraining(
                clubId,
                coachId,
                date,
                startTime,
                endTime
        );
    }

    private void coachHasIndividualTrainings(
            IndividualTraining... trainings
    ) {
        when(individualTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        date,
                        ACTIVE
                ))
                .thenReturn(List.of(trainings));
    }

    @Test
    void shouldRejectGroupTrainingOverlappingAvailableIndividualSlot() {

        coachHasIndividualTrainings(
                individualSlot(LocalTime.of(10, 0), LocalTime.of(11, 30))
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Coach has an overlapping individual training slot",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectGroupTrainingOverlappingBookedIndividualSlot() {

        IndividualTraining booked =
                individualSlot(LocalTime.of(10, 0), LocalTime.of(11, 30));
        booked.book(UUID.randomUUID());

        coachHasIndividualTrainings(booked);

        assertThrows(
                IllegalStateException.class,
                () -> service.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0),
                        "BEGINNER"
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldAllowGroupTrainingAfterIndividualSlot() {

        coachHasIndividualTrainings(
                individualSlot(LocalTime.of(10, 0), LocalTime.of(11, 30))
        );

        when(trainingRepository.save(any(GroupTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GroupTraining result = service.createGroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 30),
                LocalTime.of(12, 30),
                "BEGINNER"
        );

        assertNotNull(result);

        verify(trainingRepository)
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectUpdatingGroupTrainingToOverlappingTime() {

        UUID trainingId = UUID.randomUUID();

        GroupTraining training =
                mock(GroupTraining.class);

        when(training.getStatus())
                .thenReturn(GroupTraining.TrainingStatus.scheduled);

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.of(training));

        coachHasIndividualTrainings(
                individualSlot(LocalTime.of(10, 0), LocalTime.of(12, 0))
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateGroupTraining(
                        clubId,
                        trainingId,
                        coachId,
                        date,
                        LocalTime.of(10, 30),
                        LocalTime.of(11, 30),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Coach has an overlapping individual training slot",
                exception.getMessage()
        );

        verify(training, never()).updateDetails(
                any(UUID.class),
                any(LocalDate.class),
                any(LocalTime.class),
                any(LocalTime.class),
                any(String.class)
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }
}
