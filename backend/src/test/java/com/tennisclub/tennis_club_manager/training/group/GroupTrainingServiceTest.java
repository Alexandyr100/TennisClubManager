
package com.tennisclub.tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Set;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingRepository;

import com.tennisclub.tennis_club_manager.User;
import com.tennisclub.tennis_club_manager.UserRepo;
import com.tennisclub.tennis_club_manager.Role;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GroupTrainingServiceTest {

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
    private final UUID playerId = UUID.randomUUID();

    private GroupTraining createFutureTraining() {
        return new GroupTraining(
                clubId,
                UUID.randomUUID(),
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );
    }

    private void mockTraining(GroupTraining training) {
        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        )).thenReturn(Optional.of(training));
    }

    private void mockSave() {
        when(enrollmentRepository.save(
                any(GroupEnrollment.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );
    }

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
    void shouldEnrollPlayerAsMain() {

        mockTraining(createFutureTraining());

        when(enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.main
                )).thenReturn(3L);

        when(enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(0L);

        mockSave();

        GroupEnrollment result = service.enrollPlayer(
                clubId, trainingId, playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                result.getStatus()
        );

        assertNull(result.getQueuePosition());
        assertEquals(playerId, result.getPlayerId());

        verify(enrollmentRepository).save(
                any(GroupEnrollment.class)
        );
    }

    @Test
    void shouldEnrollPlayerAsReserve() {

        mockTraining(createFutureTraining());

        when(enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.main
                )).thenReturn(4L);

        when(enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(1L);

        mockSave();

        GroupEnrollment result = service.enrollPlayer(
                clubId, trainingId, playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                result.getStatus()
        );

        assertEquals(2, result.getQueuePosition());
    }

    @Test
    void shouldRejectWhenTrainingIsFull() {

        mockTraining(createFutureTraining());

        when(enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.main
                )).thenReturn(4L);

        when(enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(4L);

        assertThrows(IllegalStateException.class, () ->
                service.enrollPlayer(
                        clubId, trainingId, playerId
                )
        );

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldRejectDuplicateEnrollment() {

        mockTraining(createFutureTraining());

        when(enrollmentRepository
                .existsByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(playerId),
                        anyCollection()
                )).thenReturn(true);

        assertThrows(IllegalStateException.class, () ->
                service.enrollPlayer(
                        clubId, trainingId, playerId
                )
        );

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldRejectCancelledTraining() {

        GroupTraining training = mock(GroupTraining.class);

        when(training.getStatus()).thenReturn(
                GroupTraining.TrainingStatus.cancelled
        );

        mockTraining(training);

        assertThrows(IllegalStateException.class, () ->
                service.enrollPlayer(
                        clubId, trainingId, playerId
                )
        );

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldRejectPastTraining() {

        GroupTraining training = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                LocalDate.now().minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );

        mockTraining(training);

        assertThrows(IllegalStateException.class, () ->
                service.enrollPlayer(
                        clubId, trainingId, playerId
                )
        );

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldRejectTrainingNotFound() {

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        )).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () ->
                service.enrollPlayer(
                        clubId, trainingId, playerId
                )
        );

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldPromoteFirstReserveWhenMainCancels() {

        mockTraining(createFutureTraining());

        GroupEnrollment mainPlayer = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment firstReserve = new GroupEnrollment(
                trainingId,
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        GroupEnrollment secondReserve = new GroupEnrollment(
                trainingId,
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(playerId),
                        anyCollection()
                )).thenReturn(Optional.of(mainPlayer));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(Optional.of(firstReserve));

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(List.of(secondReserve));

        service.cancelEnrollment(
                clubId, trainingId, playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                mainPlayer.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                firstReserve.getStatus()
        );

        assertNull(firstReserve.getQueuePosition());
        assertEquals(1, secondReserve.getQueuePosition());

        verify(enrollmentRepository)
                .saveAndFlush(mainPlayer);

        verify(enrollmentRepository)
                .saveAndFlush(firstReserve);

        verify(enrollmentRepository)
                .saveAll(List.of(secondReserve));
    }

    @Test
    void shouldReorderReservesAfterReserveCancels() {

        mockTraining(createFutureTraining());

        GroupEnrollment firstReserve = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        GroupEnrollment secondReserve = new GroupEnrollment(
                trainingId,
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(playerId),
                        anyCollection()
                )).thenReturn(Optional.of(firstReserve));

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(List.of(secondReserve));

        service.cancelEnrollment(
                clubId, trainingId, playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                firstReserve.getStatus()
        );

        assertNull(firstReserve.getQueuePosition());

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                secondReserve.getStatus()
        );

        assertEquals(1, secondReserve.getQueuePosition());

        verify(enrollmentRepository, never())
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        any(), any()
                );
    }

    @Test
    void shouldCancelMainWithoutReserves() {

        mockTraining(createFutureTraining());

        GroupEnrollment mainPlayer = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(playerId),
                        anyCollection()
                )).thenReturn(Optional.of(mainPlayer));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(Optional.empty());

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(List.of());

        service.cancelEnrollment(
                clubId, trainingId, playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                mainPlayer.getStatus()
        );

        verify(enrollmentRepository)
                .saveAndFlush(mainPlayer);
    }

    @Test
    void shouldRejectCancellationWithoutEnrollment() {

        mockTraining(createFutureTraining());

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(playerId),
                        anyCollection()
                )).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () ->
                service.cancelEnrollment(
                        clubId, trainingId, playerId
                )
        );

        verify(enrollmentRepository, never())
                .saveAndFlush(any());
    }

    @Test
    void shouldRejectCancellationWhenTrainingNotFound() {

        when(trainingRepository
                .findByIdAndClubIdForUpdate(
                        trainingId, clubId
                )).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () ->
                service.cancelEnrollment(
                        clubId, trainingId, playerId
                )
        );

        verifyNoInteractions(enrollmentRepository);
    }


    @Test
    void shouldCreateGroupTrainingSuccessfully() {

        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of());

        when(trainingRepository.save(
                any(GroupTraining.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        GroupTraining result = service.createGroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        assertEquals(clubId, result.getClubId());
        assertEquals(coachId, result.getCoachId());
        assertEquals(date, result.getScheduledDate());

        assertEquals(
                LocalTime.of(10, 0),
                result.getStartTime()
        );

        assertEquals(
                LocalTime.of(11, 30),
                result.getEndTime()
        );

        assertEquals(
                GroupTraining.TrainingStatus.scheduled,
                result.getStatus()
        );

        verify(trainingRepository).save(
                any(GroupTraining.class)
        );
    }

    @Test
    void shouldRejectOverlappingGroupTraining() {

        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining existing = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(existing));

        assertThrows(IllegalStateException.class, () ->
                service.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0),
                        "INTERMEDIATE"
                )
        );

        verify(trainingRepository, never()).save(any());
    }

    @Test
    void shouldAllowAdjacentGroupTrainings() {

        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining existing = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(existing));

        when(trainingRepository.save(
                any(GroupTraining.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        GroupTraining result = service.createGroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 30),
                LocalTime.of(12, 30),
                "INTERMEDIATE"
        );

        assertNotNull(result);

        assertEquals(
                LocalTime.of(11, 30),
                result.getStartTime()
        );

        verify(trainingRepository).save(
                any(GroupTraining.class)
        );
    }

    @Test
    void shouldRejectCreatingPastTraining() {

        UUID coachId = UUID.randomUUID();

        LocalDate pastDate =
                LocalDate.now().minusDays(1);

        assertThrows(IllegalStateException.class, () ->
                service.createGroupTraining(
                        clubId,
                        coachId,
                        pastDate,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        verify(trainingRepository, never()).save(any());
    }

    @Test
    void shouldRejectCreatingTrainingWithInvalidTime() {

        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        assertThrows(IllegalArgumentException.class, () ->
                service.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                )
        );

        verify(trainingRepository, never()).save(any());
    }


    @Test
    void shouldCancelScheduledGroupTraining() {

        GroupTraining training = createFutureTraining();

        mockTraining(training);

        when(trainingRepository.save(training))
                .thenReturn(training);

        GroupTraining result = service.cancelGroupTraining(
                clubId,
                trainingId
        );

        assertEquals(
                GroupTraining.TrainingStatus.cancelled,
                result.getStatus()
        );

        assertSame(training, result);

        verify(trainingRepository)
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                );

        verify(trainingRepository).save(training);
    }

    @Test
    void shouldRejectCancellingAlreadyCancelledTraining() {

        GroupTraining training = createFutureTraining();

        training.cancel();

        mockTraining(training);

        assertThrows(IllegalStateException.class, () ->
                service.cancelGroupTraining(
                        clubId,
                        trainingId
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectCancellingNonExistingTraining() {

        when(trainingRepository
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                )).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () ->
                service.cancelGroupTraining(
                        clubId,
                        trainingId
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldUpdateGroupTrainingSuccessfully() {

        GroupTraining training = createFutureTraining();

        UUID newCoachId = UUID.randomUUID();
        LocalDate newDate = LocalDate.now().plusDays(40);

        mockTraining(training);

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        newCoachId,
                        newDate,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of());

        when(trainingRepository.save(training))
                .thenReturn(training);

        GroupTraining result = service.updateGroupTraining(
                clubId,
                trainingId,
                newCoachId,
                newDate,
                LocalTime.of(12, 0),
                LocalTime.of(13, 30),
                "INTERMEDIATE"
        );

        assertEquals(newCoachId, result.getCoachId());
        assertEquals(newDate, result.getScheduledDate());

        assertEquals(
                LocalTime.of(12, 0),
                result.getStartTime()
        );

        assertEquals(
                LocalTime.of(13, 30),
                result.getEndTime()
        );

        assertEquals("INTERMEDIATE", result.getLevel());

        verify(trainingRepository).save(training);
    }

    @Test
    void shouldRejectUpdateWithOverlappingTraining() {

        GroupTraining training = createFutureTraining();

        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(40);

        GroupTraining existing = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        mockTraining(training);

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(existing));

        assertThrows(IllegalStateException.class, () ->
                service.updateGroupTraining(
                        clubId,
                        trainingId,
                        coachId,
                        date,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0),
                        "INTERMEDIATE"
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectUpdatingCancelledTraining() {

        GroupTraining training = createFutureTraining();

        training.cancel();

        mockTraining(training);

        assertThrows(IllegalStateException.class, () ->
                service.updateGroupTraining(
                        clubId,
                        trainingId,
                        UUID.randomUUID(),
                        LocalDate.now().plusDays(40),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }
    @Test
    void shouldRejectUpdateWithInvalidTime() {

        assertThrows(IllegalArgumentException.class, () ->
                service.updateGroupTraining(
                        clubId,
                        trainingId,
                        UUID.randomUUID(),
                        LocalDate.now().plusDays(40),
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                )
        );

        verifyNoInteractions(trainingRepository);
    }

    @Test
    void shouldRejectUpdatingNonExistingTraining() {

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.empty());

        assertThrows(GroupTrainingNotFoundException.class, () ->
                service.updateGroupTraining(
                        clubId,
                        trainingId,
                        UUID.randomUUID(),
                        LocalDate.now().plusDays(40),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldAllowUpdatingToAdjacentTime() {

        GroupTraining training = createFutureTraining();

        UUID coachId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(40);

        GroupTraining existing = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        mockTraining(training);

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                )).thenReturn(List.of(existing));

        when(trainingRepository.save(training))
                .thenReturn(training);

        GroupTraining result = service.updateGroupTraining(
                clubId,
                trainingId,
                coachId,
                date,
                LocalTime.of(11, 30),
                LocalTime.of(12, 30),
                "ADVANCED"
        );

        assertNotNull(result);

        assertEquals(
                LocalTime.of(11, 30),
                result.getStartTime()
        );

        verify(trainingRepository).save(training);
    }

    @Test
    void shouldNotConflictWithItself() {

        GroupTraining training = createFutureTraining();

        mockTraining(training);

        when(trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        eq(clubId),
                        eq(training.getCoachId()),
                        eq(training.getScheduledDate()),
                        eq(GroupTraining.TrainingStatus.scheduled)
                )).thenReturn(List.of(training));

        when(trainingRepository.save(training))
                .thenReturn(training);

        GroupTraining result = service.updateGroupTraining(
                clubId,
                trainingId,
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                "ADVANCED"
        );

        assertEquals("ADVANCED", result.getLevel());

        verify(trainingRepository).save(training);
    }


    @Test
    void shouldReturnParticipantsAndAvailableSlots() {

        GroupTraining training = createFutureTraining();

        GroupEnrollment mainPlayer = new GroupEnrollment(
                trainingId,
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment reserve1 = new GroupEnrollment(
                trainingId,
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        GroupEnrollment reserve2 = new GroupEnrollment(
                trainingId,
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        when(trainingRepository.findByIdAndClubId(
                trainingId, clubId
        )).thenReturn(Optional.of(training));

        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                trainingId,
                Set.of(GroupEnrollment.EnrollmentStatus.main)
        )).thenReturn(List.of(mainPlayer));

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(List.of(reserve1, reserve2));

        GroupTrainingParticipantsResponse result =
                service.getParticipants(clubId, trainingId);

        assertEquals(trainingId, result.trainingId());

        assertEquals(1, result.mainPlayers().size());
        assertEquals(2, result.reserves().size());

        assertEquals(3, result.freeMainSlots());
        assertEquals(2, result.freeReserveSlots());

        assertEquals(1, result.reserves().get(0).queuePosition());
        assertEquals(2, result.reserves().get(1).queuePosition());
    }

    @Test
    void shouldReturnEmptyParticipantsList() {

        GroupTraining training = createFutureTraining();

        when(trainingRepository.findByIdAndClubId(
                trainingId, clubId
        )).thenReturn(Optional.of(training));

        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                trainingId,
                Set.of(GroupEnrollment.EnrollmentStatus.main)
        )).thenReturn(List.of());

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(List.of());

        GroupTrainingParticipantsResponse result =
                service.getParticipants(clubId, trainingId);

        assertTrue(result.mainPlayers().isEmpty());
        assertTrue(result.reserves().isEmpty());

        assertEquals(4, result.freeMainSlots());
        assertEquals(4, result.freeReserveSlots());
    }

    @Test
    void shouldReturnZeroFreeSlotsWhenTrainingIsFull() {

        GroupTraining training = createFutureTraining();

        List<GroupEnrollment> mainPlayers = List.of(
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.main, null),
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.main, null),
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.main, null),
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.main, null)
        );

        List<GroupEnrollment> reserves = List.of(
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve, 1),
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve, 2),
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve, 3),
                new GroupEnrollment(trainingId, UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve, 4)
        );

        when(trainingRepository.findByIdAndClubId(
                trainingId, clubId
        )).thenReturn(Optional.of(training));

        when(enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                trainingId,
                Set.of(GroupEnrollment.EnrollmentStatus.main)
        )).thenReturn(mainPlayers);

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(reserves);

        GroupTrainingParticipantsResponse result =
                service.getParticipants(clubId, trainingId);

        assertEquals(4, result.mainPlayers().size());
        assertEquals(4, result.reserves().size());

        assertEquals(0, result.freeMainSlots());
        assertEquals(0, result.freeReserveSlots());
    }

    @Test
    void shouldRejectParticipantsRequestForMissingTraining() {

        when(trainingRepository.findByIdAndClubId(
                trainingId, clubId
        )).thenReturn(Optional.empty());

        assertThrows(GroupTrainingNotFoundException.class, () ->
                service.getParticipants(clubId, trainingId)
        );

        verifyNoInteractions(enrollmentRepository);
    }

    @Test
    void shouldRejectParticipantsRequestFromAnotherClub() {

        UUID anotherClubId = UUID.randomUUID();

        when(trainingRepository.findByIdAndClubId(
                trainingId, anotherClubId
        )).thenReturn(Optional.empty());

        assertThrows(GroupTrainingNotFoundException.class, () ->
                service.getParticipants(anotherClubId, trainingId)
        );

        verifyNoInteractions(enrollmentRepository);
    }

    @Test
    void shouldRejectOverlappingMainTraining() {

        GroupTraining training = createFutureTraining();
        UUID playerId = UUID.randomUUID();
        UUID existingTrainingId = UUID.randomUUID();

        GroupTraining existingTraining = new GroupTraining(
                clubId,
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                "BEGINNER"
        );

        GroupEnrollment existingEnrollment = new GroupEnrollment(
                existingTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        mockTraining(training);

        when(enrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(existingEnrollment));

        when(trainingRepository.findByIdAndClubId(
                existingTrainingId,
                clubId
        )).thenReturn(Optional.of(existingTraining));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.enrollPlayer(
                        clubId,
                        trainingId,
                        playerId
                )
        );

        assertEquals(
                "Player already has an overlapping group training",
                exception.getMessage()
        );

        verify(enrollmentRepository, never())
                .save(any(GroupEnrollment.class));
    }

    @Test
    void shouldAllowAdjacentMainTrainings() {

        GroupTraining training = createFutureTraining();
        UUID playerId = UUID.randomUUID();
        UUID existingTrainingId = UUID.randomUUID();

        GroupTraining existingTraining = new GroupTraining(
                clubId,
                training.getCoachId(),
                training.getScheduledDate(),
                training.getEndTime(),
                training.getEndTime().plusMinutes(30),
                "BEGINNER"
        );

        GroupEnrollment existingEnrollment = new GroupEnrollment(
                existingTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        mockTraining(training);

        when(enrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(existingEnrollment));

        when(trainingRepository.findByIdAndClubId(
                existingTrainingId,
                clubId
        )).thenReturn(Optional.of(existingTraining));

        when(enrollmentRepository.save(
                any(GroupEnrollment.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        GroupEnrollment result = service.enrollPlayer(
                clubId,
                trainingId,
                playerId
        );

        assertNotNull(result);

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                result.getStatus()
        );

        verify(enrollmentRepository)
                .save(any(GroupEnrollment.class));
    }

    @Test
    void shouldAllowReserveEnrollmentWithOverlappingTraining() {

        GroupTraining training = createFutureTraining();
        UUID playerId = UUID.randomUUID();

        mockTraining(training);

        // All four main places are occupied
        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                trainingId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(4L);

        when(enrollmentRepository.save(
                any(GroupEnrollment.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        GroupEnrollment result = service.enrollPlayer(
                clubId,
                trainingId,
                playerId
        );

        assertNotNull(result);

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                result.getStatus()
        );

        assertEquals(1, result.getQueuePosition());

        // Conflict checks are only required for MAIN
        verify(enrollmentRepository, never())
                .findByPlayerIdAndStatus(
                        playerId,
                        GroupEnrollment.EnrollmentStatus.main
                );
    }

    @Test
    void shouldIgnoreCancelledTrainingWhenEnrolling() {

        GroupTraining training = createFutureTraining();
        UUID playerId = UUID.randomUUID();
        UUID existingTrainingId = UUID.randomUUID();

        GroupTraining existingTraining = new GroupTraining(
                clubId,
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                "BEGINNER"
        );

        existingTraining.cancel();

        GroupEnrollment existingEnrollment = new GroupEnrollment(
                existingTrainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        mockTraining(training);

        when(enrollmentRepository.findByPlayerIdAndStatus(
                playerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(existingEnrollment));

        when(trainingRepository.findByIdAndClubId(
                existingTrainingId,
                clubId
        )).thenReturn(Optional.of(existingTraining));

        when(enrollmentRepository.save(
                any(GroupEnrollment.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        GroupEnrollment result = service.enrollPlayer(
                clubId,
                trainingId,
                playerId
        );

        assertNotNull(result);

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                result.getStatus()
        );

        verify(enrollmentRepository)
                .save(any(GroupEnrollment.class));
    }

    @Test
    void shouldPromoteFirstReserveWithoutConflict() {

        GroupTraining training = createFutureTraining();
        UUID playerId = UUID.randomUUID();
        UUID reservePlayerId = UUID.randomUUID();

        GroupEnrollment mainPlayer = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment reserve = new GroupEnrollment(
                trainingId,
                reservePlayerId,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        mockTraining(training);

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        trainingId,
                        playerId,
                        Set.of(
                                GroupEnrollment.EnrollmentStatus.main,
                                GroupEnrollment.EnrollmentStatus.reserve
                        )
                )).thenReturn(Optional.of(mainPlayer));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(Optional.of(reserve));

        GroupEnrollment result = service.cancelEnrollment(
                clubId,
                trainingId,
                playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                result.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                reserve.getStatus()
        );

        assertNull(reserve.getQueuePosition());

        verify(enrollmentRepository).saveAndFlush(reserve);
    }

    @Test
    void shouldSkipReserveWithConflict() {

        GroupTraining training = createFutureTraining();

        UUID playerId = UUID.randomUUID();
        UUID firstReserveId = UUID.randomUUID();
        UUID secondReserveId = UUID.randomUUID();
        UUID otherTrainingId = UUID.randomUUID();

        GroupEnrollment mainPlayer = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment firstReserve = new GroupEnrollment(
                trainingId,
                firstReserveId,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        GroupEnrollment secondReserve = new GroupEnrollment(
                trainingId,
                secondReserveId,
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        // First reserve has another main training
        GroupEnrollment conflictingEnrollment =
                new GroupEnrollment(
                        otherTrainingId,
                        firstReserveId,
                        GroupEnrollment.EnrollmentStatus.main,
                        null
                );

        GroupTraining conflictingTraining = new GroupTraining(
                clubId,
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                "BEGINNER"
        );

        mockTraining(training);

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        trainingId,
                        playerId,
                        Set.of(
                                GroupEnrollment.EnrollmentStatus.main,
                                GroupEnrollment.EnrollmentStatus.reserve
                        )
                )).thenReturn(Optional.of(mainPlayer));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(Optional.of(firstReserve));

        when(enrollmentRepository.findByPlayerIdAndStatus(
                firstReserveId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(conflictingEnrollment));

        when(trainingRepository.findByIdAndClubId(
                otherTrainingId,
                clubId
        )).thenReturn(Optional.of(conflictingTraining));


        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                ))
                .thenReturn(List.of(firstReserve, secondReserve))
                .thenReturn(List.of(firstReserve));

        service.cancelEnrollment(
                clubId,
                trainingId,
                playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                firstReserve.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                secondReserve.getStatus()
        );

        assertEquals(1, firstReserve.getQueuePosition());
        assertNull(secondReserve.getQueuePosition());

        verify(enrollmentRepository).saveAndFlush(secondReserve);
        verify(enrollmentRepository, never())
                .saveAndFlush(firstReserve);
    }

    @Test
    void shouldNotPromoteReserveWhenAllHaveConflicts() {

        GroupTraining training = createFutureTraining();

        UUID playerId = UUID.randomUUID();
        UUID reservePlayerId = UUID.randomUUID();
        UUID otherTrainingId = UUID.randomUUID();

        GroupEnrollment mainPlayer = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment reserve = new GroupEnrollment(
                trainingId,
                reservePlayerId,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        GroupEnrollment conflictingEnrollment =
                new GroupEnrollment(
                        otherTrainingId,
                        reservePlayerId,
                        GroupEnrollment.EnrollmentStatus.main,
                        null
                );

        GroupTraining conflictingTraining = new GroupTraining(
                clubId,
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                "BEGINNER"
        );

        mockTraining(training);

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        trainingId,
                        playerId,
                        Set.of(
                                GroupEnrollment.EnrollmentStatus.main,
                                GroupEnrollment.EnrollmentStatus.reserve
                        )
                )).thenReturn(Optional.of(mainPlayer));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(Optional.of(reserve));

        when(enrollmentRepository.findByPlayerIdAndStatus(
                reservePlayerId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(List.of(conflictingEnrollment));

        when(trainingRepository.findByIdAndClubId(
                otherTrainingId,
                clubId
        )).thenReturn(Optional.of(conflictingTraining));

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                )).thenReturn(List.of(reserve));

        service.cancelEnrollment(
                clubId,
                trainingId,
                playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                mainPlayer.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                reserve.getStatus()
        );

        assertEquals(1, reserve.getQueuePosition());

        verify(enrollmentRepository, never())
                .saveAndFlush(reserve);
    }

    @Test
    void shouldNotBypassExistingReservesWhenMainSpotIsEmpty() {
        mockTraining(createFutureTraining());

        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                trainingId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(3L);

        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                trainingId,
                GroupEnrollment.EnrollmentStatus.reserve
        )).thenReturn(2L);

        mockSave();

        GroupEnrollment result = service.enrollPlayer(
                clubId, trainingId, playerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                result.getStatus()
        );
        assertEquals(3, result.getQueuePosition());
    }

    @Test
    void shouldRejectCancellationOfEnrollmentAfterTrainingStarted() {
        GroupTraining pastTraining = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                LocalDate.now().minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );

        mockTraining(pastTraining);

        assertThrows(IllegalStateException.class, () ->
                service.cancelEnrollment(
                        clubId, trainingId, playerId
                )
        );

        verifyNoInteractions(enrollmentRepository);
    }

    @Test
    void shouldRejectCancellationOfPastGroupTraining() {
        GroupTraining pastTraining = new GroupTraining(
                clubId,
                UUID.randomUUID(),
                LocalDate.now().minusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );

        mockTraining(pastTraining);

        assertThrows(IllegalStateException.class, () ->
                service.cancelGroupTraining(
                        clubId, trainingId
                )
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectNewPlayerWhenReserveQueueIsFull() {
        mockTraining(createFutureTraining());

        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                trainingId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(3L);

        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                trainingId,
                GroupEnrollment.EnrollmentStatus.reserve
        )).thenReturn(4L);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.enrollPlayer(
                        clubId,
                        trainingId,
                        playerId
                )
        );

        assertEquals("Training is full", exception.getMessage());

        verify(enrollmentRepository, never())
                .save(any(GroupEnrollment.class));
    }

    @Test
    void shouldRejectCreatingTrainingWithNonExistentCoach() {
        UUID coachId = UUID.randomUUID();

        doReturn(Optional.empty())
                .when(userRepo)
                .findByIdAndClubId(coachId, clubId);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.createGroupTraining(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Coach not found in this club",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectCreatingTrainingWithPlayerAsCoach() {
        UUID coachId = UUID.randomUUID();

        User player = User.builder()
                .role(Role.player)
                .build();

        doReturn(Optional.of(player))
                .when(userRepo)
                .findByIdAndClubId(coachId, clubId);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.createGroupTraining(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Selected user is not a coach",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectCreatingTrainingWithCoachFromAnotherClub() {
        UUID coachId = UUID.randomUUID();

        // The coach is not found within the requested club.
        doReturn(Optional.empty())
                .when(userRepo)
                .findByIdAndClubId(coachId, clubId);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createGroupTraining(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        verify(userRepo).findByIdAndClubId(
                coachId,
                clubId
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectUpdatingTrainingWithNonExistentCoach() {
        UUID coachId = UUID.randomUUID();

        mockTraining(createFutureTraining());

        doReturn(Optional.empty())
                .when(userRepo)
                .findByIdAndClubId(coachId, clubId);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.updateGroupTraining(
                        clubId,
                        trainingId,
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Coach not found in this club",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldRejectUpdatingTrainingWithPlayerAsCoach() {
        UUID coachId = UUID.randomUUID();

        mockTraining(createFutureTraining());

        User player = User.builder()
                .role(Role.player)
                .build();

        doReturn(Optional.of(player))
                .when(userRepo)
                .findByIdAndClubId(coachId, clubId);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.updateGroupTraining(
                        clubId,
                        trainingId,
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Selected user is not a coach",
                exception.getMessage()
        );

        verify(trainingRepository, never())
                .save(any(GroupTraining.class));
    }

    @Test
    void shouldReturnDetailedGroupTrainingInformation() {
        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        User coach = User.builder()
                .firstName("Ivan")
                .lastName("Petrov")
                .role(Role.coach)
                .build();

        when(userRepo.findByIdAndClubId(
                coachId,
                clubId
        )).thenReturn(Optional.of(coach));

        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                training.getId(),
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(3L);

        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                training.getId(),
                GroupEnrollment.EnrollmentStatus.reserve
        )).thenReturn(2L);

        GroupTrainingResponse response =
                service.getDetailedTrainingResponse(
                        clubId,
                        training
                );

        assertEquals("Ivan", response.coachFirstName());
        assertEquals("Petrov", response.coachLastName());

        assertEquals(3L, response.mainPlayersCount());
        assertEquals(2L, response.reservePlayersCount());

        assertEquals(coachId, response.coachId());
        assertEquals(clubId, response.clubId());

        assertNull(response.myEnrollmentStatus());
        assertNull(response.myReservePosition());
    }

    @Test
    void shouldRejectDetailedTrainingFromAnotherClub() {
        UUID clubId = UUID.randomUUID();
        UUID anotherClubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();

        GroupTraining training = new GroupTraining(
                anotherClubId,
                coachId,
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        assertThrows(
                GroupTrainingNotFoundException.class,
                () -> service.getDetailedTrainingResponse(
                        clubId,
                        training
                )
        );

        verify(enrollmentRepository, never())
                .countByGroupTrainingIdAndStatus(
                        any(),
                        any()
                );
    }

    @Test
    void shouldReturnMainEnrollmentStatusForCurrentPlayer() {
        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        UUID trainingId = UUID.randomUUID();
        ReflectionTestUtils.setField(training, "id", trainingId);

        User coach = User.builder()
                .firstName("Ivan")
                .lastName("Petrov")
                .role(Role.coach)
                .build();

        when(userRepo.findByIdAndClubId(
                coachId, clubId
        )).thenReturn(Optional.of(coach));

        GroupEnrollment enrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(training.getId()),
                        eq(playerId),
                        any()
                )).thenReturn(Optional.of(enrollment));

        GroupTrainingResponse response =
                service.getDetailedTrainingResponse(
                        clubId,
                        training,
                        playerId
                );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                response.myEnrollmentStatus()
        );

        assertNull(response.myReservePosition());
    }

    @Test
    void shouldReturnReservePositionForCurrentPlayer() {
        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        UUID trainingId = UUID.randomUUID();
        ReflectionTestUtils.setField(training, "id", trainingId);

        User coach = User.builder()
                .firstName("Ivan")
                .lastName("Petrov")
                .role(Role.coach)
                .build();

        when(userRepo.findByIdAndClubId(
                coachId, clubId
        )).thenReturn(Optional.of(coach));

        GroupEnrollment enrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(training.getId()),
                        eq(playerId),
                        any()
                )).thenReturn(Optional.of(enrollment));

        GroupTrainingResponse response =
                service.getDetailedTrainingResponse(
                        clubId,
                        training,
                        playerId
                );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                response.myEnrollmentStatus()
        );

        assertEquals(
                2,
                response.myReservePosition()
        );
    }

    @Test
    void shouldRejectInvalidGroupTrainingDateRange() {
        UUID clubId = UUID.randomUUID();

        LocalDate startDate = LocalDate.now().plusDays(20);
        LocalDate endDate = LocalDate.now().plusDays(10);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.getDetailedScheduledTrainingsByDateRange(
                        clubId,
                        startDate,
                        endDate
                )
        );

        assertEquals(
                "End date must not be before start date",
                exception.getMessage()
        );

        verifyNoInteractions(trainingRepository);
    }
}