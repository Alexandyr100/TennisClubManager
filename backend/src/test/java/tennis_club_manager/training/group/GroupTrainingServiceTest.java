
package tennis_club_manager.training.group;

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

@ExtendWith(MockitoExtension.class)
class GroupTrainingServiceTest {

    @Mock
    private GroupTrainingRepository trainingRepository;

    @Mock
    private GroupEnrollmentRepository enrollmentRepository;

    @InjectMocks
    private GroupTrainingService service;

    private final UUID clubId = UUID.randomUUID();
    private final UUID trainingId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    // Създава валидна бъдеща тренировка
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

}
