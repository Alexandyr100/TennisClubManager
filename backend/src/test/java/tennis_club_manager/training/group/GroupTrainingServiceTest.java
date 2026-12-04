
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

    // Симулира намиране на тренировка
    private void mockTraining(GroupTraining training) {
        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        )).thenReturn(Optional.of(training));
    }

    // Симулира записването в базата данни
    private void mockSave() {
        when(enrollmentRepository.save(
                any(GroupEnrollment.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );
    }

    // 1. Записване като основен участник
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

    // 2. Записване като резерва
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

    // 3. Отказ, когато всички места са заети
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

    // 4. Отказ при повторно записване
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

    // 5. Отказ за отменена тренировка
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

    // 6. Отказ за вече започнала тренировка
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

    // 7. Отказ при несъществуваща тренировка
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
}
