package tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tennis_club_manager.training.individual.IndividualTrainingSlot;
import tennis_club_manager.training.individual.IndividualTrainingSlotRepository;
import tennis_club_manager.training.individual.IndividualTrainingReservationRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import tennis_club_manager.training.TrainingActorLock;

import tennis_club_manager.User;
import tennis_club_manager.UserRepo;
import tennis_club_manager.Role;

import org.junit.jupiter.api.BeforeEach;

@ExtendWith(MockitoExtension.class)
class GroupTrainingIndividualConflictTest {

    @Mock
    private GroupTrainingRepository trainingRepository;

    @Mock
    private GroupEnrollmentRepository enrollmentRepository;

    @Mock
    private IndividualTrainingSlotRepository individualSlotRepository;

    @Mock
    private IndividualTrainingReservationRepository individualReservationRepository;

    @Mock
    private TrainingActorLock trainingActorLock;

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private GroupTrainingService service;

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

    @Test
    void shouldRejectGroupTrainingOverlappingIndividualSlot() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        when(slot.getStartTime())
                .thenReturn(LocalTime.of(10, 0));

        when(slot.getEndTime())
                .thenReturn(LocalTime.of(11, 30));

        when(individualSlotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        date,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                ))
                .thenReturn(List.of(slot));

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
    void shouldAllowGroupTrainingAfterIndividualSlot() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        when(slot.getEndTime())
                .thenReturn(LocalTime.of(11, 30));

        when(individualSlotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        date,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                ))
                .thenReturn(List.of(slot));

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

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID trainingId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training =
                mock(GroupTraining.class);

        when(training.getStatus())
                .thenReturn(GroupTraining.TrainingStatus.scheduled);

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.of(training));

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        when(slot.getStartTime())
                .thenReturn(LocalTime.of(10, 0));

        when(slot.getEndTime())
                .thenReturn(LocalTime.of(12, 0));

        when(individualSlotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        date,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                ))
                .thenReturn(List.of(slot));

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
