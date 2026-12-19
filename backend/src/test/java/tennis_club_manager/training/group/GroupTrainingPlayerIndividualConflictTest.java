package tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tennis_club_manager.training.individual.IndividualTrainingReservation;
import tennis_club_manager.training.individual.IndividualTrainingReservationRepository;
import tennis_club_manager.training.individual.IndividualTrainingSlot;
import tennis_club_manager.training.individual.IndividualTrainingSlotRepository;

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
class GroupTrainingPlayerIndividualConflictTest {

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
    void shouldRejectPlayerWithOverlappingIndividualTraining() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID trainingId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        )).thenReturn(Optional.of(training));

        when(individualReservationRepository.findByPlayerIdAndStatus(
                playerId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(List.of(reservation));

        when(individualSlotRepository.findById(slotId))
                .thenReturn(Optional.of(slot));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.enrollPlayer(
                        clubId,
                        trainingId,
                        playerId
                )
        );

        assertEquals(
                "Player already has an overlapping individual training",
                exception.getMessage()
        );

        verify(enrollmentRepository, never())
                .save(any(GroupEnrollment.class));
    }

    @Test
    void shouldAllowPlayerWithNonOverlappingIndividualTraining() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID trainingId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "BEGINNER"
        );

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        )).thenReturn(Optional.of(training));

        when(individualReservationRepository.findByPlayerIdAndStatus(
                playerId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(List.of(reservation));

        when(individualSlotRepository.findById(slotId))
                .thenReturn(Optional.of(slot));

        when(enrollmentRepository.save(any(GroupEnrollment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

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

        verify(enrollmentRepository).save(
                any(GroupEnrollment.class)
        );
    }

    @Test
    void shouldAllowReserveDespiteIndividualTrainingConflict() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        UUID trainingId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        )).thenReturn(Optional.of(training));

        // All 4 main positions are occupied
        when(enrollmentRepository.countByGroupTrainingIdAndStatus(
                trainingId,
                GroupEnrollment.EnrollmentStatus.main
        )).thenReturn(4L);

        when(enrollmentRepository.save(any(GroupEnrollment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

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

        verifyNoInteractions(
                individualReservationRepository,
                individualSlotRepository
        );

        var lockOrder = inOrder(
                trainingActorLock,
                trainingRepository
        );

        lockOrder.verify(trainingActorLock)
                .lockClub(clubId);

        lockOrder.verify(trainingActorLock)
                .lockPlayer(playerId);

        lockOrder.verify(trainingRepository)
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                );
    }
    @Test
    void shouldSkipConflictingReserveAndPromoteNextEligiblePlayer() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID trainingId = UUID.randomUUID();
        UUID leavingPlayerId = UUID.randomUUID();
        UUID firstReserveId = UUID.randomUUID();
        UUID secondReserveId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        GroupEnrollment mainEnrollment = new GroupEnrollment(
                trainingId,
                leavingPlayerId,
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

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        firstReserveId
                );

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.of(training));

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(leavingPlayerId),
                        any()
                ))
                .thenReturn(Optional.of(mainEnrollment));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                ))
                .thenReturn(Optional.of(firstReserve));


        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                ))
                .thenReturn(List.of(firstReserve, secondReserve))
                .thenReturn(List.of(firstReserve));

        when(individualReservationRepository.findByPlayerIdAndStatus(
                firstReserveId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(List.of(reservation));

        when(individualSlotRepository.findById(slotId))
                .thenReturn(Optional.of(slot));

        service.cancelEnrollment(
                clubId,
                trainingId,
                leavingPlayerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                mainEnrollment.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                firstReserve.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                secondReserve.getStatus()
        );

        verify(enrollmentRepository)
                .saveAndFlush(secondReserve);

        verify(enrollmentRepository, never())
                .saveAndFlush(firstReserve);

        var promotionLockOrder = inOrder(
                trainingActorLock,
                trainingRepository,
                enrollmentRepository
        );

        promotionLockOrder.verify(trainingActorLock)
                .lockClub(clubId);

        promotionLockOrder.verify(trainingRepository)
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                );

        promotionLockOrder.verify(enrollmentRepository)
                .saveAndFlush(secondReserve);
    }

    @Test
    void shouldNotPromoteReserveWithIndividualTrainingConflict() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();
        UUID trainingId = UUID.randomUUID();
        UUID leavingPlayerId = UUID.randomUUID();
        UUID reservePlayerId = UUID.randomUUID();
        UUID slotId = UUID.randomUUID();

        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 30),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        GroupEnrollment mainEnrollment = new GroupEnrollment(
                trainingId,
                leavingPlayerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        GroupEnrollment reserve = new GroupEnrollment(
                trainingId,
                reservePlayerId,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.book();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        reservePlayerId
                );

        when(trainingRepository.findByIdAndClubIdForUpdate(
                trainingId,
                clubId
        )).thenReturn(Optional.of(training));

        when(enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        eq(trainingId),
                        eq(leavingPlayerId),
                        any()
                ))
                .thenReturn(Optional.of(mainEnrollment));

        when(enrollmentRepository
                .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                ))
                .thenReturn(Optional.of(reserve));

        when(enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                ))
                .thenReturn(List.of(reserve));

        when(individualReservationRepository.findByPlayerIdAndStatus(
                reservePlayerId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(List.of(reservation));

        when(individualSlotRepository.findById(slotId))
                .thenReturn(Optional.of(slot));

        service.cancelEnrollment(
                clubId,
                trainingId,
                leavingPlayerId
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                mainEnrollment.getStatus()
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                reserve.getStatus()
        );

        verify(enrollmentRepository, never())
                .saveAndFlush(reserve);
    }
}