package com.tennisclub.tennis_club_manager.training.group;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import com.tennisclub.tennis_club_manager.Role;
import com.tennisclub.tennis_club_manager.User;
import com.tennisclub.tennis_club_manager.UserRepo;
import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GroupTrainingNotificationTest {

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
    private final UUID trainingId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    @BeforeEach
    void setupValidCoach() {
        when(userRepo.findByIdAndClubId(any(UUID.class), any(UUID.class)))
                .thenReturn(Optional.of(User.builder().role(Role.coach).build()));
    }

    private GroupTraining training() {
        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(10),
                LocalTime.of(18, 0),
                LocalTime.of(19, 0),
                "Средно"
        );
        when(trainingRepository.findByIdAndClubIdForUpdate(trainingId, clubId))
                .thenReturn(Optional.of(training));
        when(trainingRepository.save(any(GroupTraining.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        return training;
    }

    @Test
    void enrolmentSendsEnrolmentNotification() {
        GroupTraining training = training();
        when(enrollmentRepository.countByGroupTrainingIdAndStatus(trainingId, GroupEnrollment.EnrollmentStatus.main))
                .thenReturn(1L);
        when(enrollmentRepository.save(any(GroupEnrollment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GroupEnrollment enrollment = service.enrollPlayer(clubId, trainingId, playerId);

        verify(trainingNotifier).groupEnrolled(training, enrollment);
    }

    @Test
    void leavingAsMainPromotesFirstReserveAndNotifiesBoth() {
        GroupTraining training = training();
        UUID reservePlayer = UUID.randomUUID();
        GroupEnrollment main = new GroupEnrollment(trainingId, playerId, GroupEnrollment.EnrollmentStatus.main, null);
        GroupEnrollment reserve = new GroupEnrollment(trainingId, reservePlayer, GroupEnrollment.EnrollmentStatus.reserve, 1);
        when(enrollmentRepository.findByGroupTrainingIdAndPlayerIdAndStatusIn(eq(trainingId), eq(playerId), anyCollection()))
                .thenReturn(Optional.of(main));
        when(enrollmentRepository.findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(trainingId, GroupEnrollment.EnrollmentStatus.reserve))
                .thenReturn(Optional.of(reserve));

        service.cancelEnrollment(clubId, trainingId, playerId);

        verify(trainingNotifier).groupEnrollmentCancelled(training, playerId);
        verify(trainingNotifier).reservePromoted(training, reservePlayer);
    }

    @Test
    void leavingAsReserveDoesNotPromoteAnyone() {
        GroupTraining training = training();
        GroupEnrollment reserve = new GroupEnrollment(trainingId, playerId, GroupEnrollment.EnrollmentStatus.reserve, 2);
        when(enrollmentRepository.findByGroupTrainingIdAndPlayerIdAndStatusIn(eq(trainingId), eq(playerId), anyCollection()))
                .thenReturn(Optional.of(reserve));

        service.cancelEnrollment(clubId, trainingId, playerId);

        verify(trainingNotifier).groupEnrollmentCancelled(training, playerId);
        verify(trainingNotifier, never()).reservePromoted(any(), any());
    }

    @Test
    void cancellingTrainingSendsCancellationNotification() {
        GroupTraining training = training();

        service.cancelGroupTraining(clubId, trainingId);

        verify(trainingNotifier).groupTrainingCancelled(training);
    }

    @Test
    void editingTrainingPassesPreviousCoachToNotification() {
        GroupTraining training = training();
        UUID newCoach = UUID.randomUUID();

        service.updateGroupTraining(
                clubId,
                trainingId,
                newCoach,
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                training.getLevel()
        );

        verify(trainingNotifier).groupTrainingUpdated(training, coachId);
    }

    @Test
    void savingTrainingWithoutChangesSendsNothing() {
        GroupTraining training = training();

        service.updateGroupTraining(
                clubId,
                trainingId,
                coachId,
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                training.getLevel()
        );

        verify(trainingNotifier, never()).groupTrainingUpdated(any(), any());
    }
}
