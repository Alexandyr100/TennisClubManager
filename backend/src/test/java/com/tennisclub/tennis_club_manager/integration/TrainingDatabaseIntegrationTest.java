package com.tennisclub.tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingReservation;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingReservationRepository;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingSlot;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingSlotRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TrainingDatabaseIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private GroupTrainingRepository groupTrainingRepository;

    @Autowired
    private GroupEnrollmentRepository groupEnrollmentRepository;

    @Autowired
    private IndividualTrainingSlotRepository individualSlotRepository;

    @Autowired
    private IndividualTrainingReservationRepository individualReservationRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void shouldSaveAndReadGroupTraining() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        LocalDate date = LocalDate.now().plusDays(3);

        GroupTraining saved = groupTrainingRepository.saveAndFlush(
                new GroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 30),
                        "Intermediate"
                )
        );

        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());

        Optional<GroupTraining> loaded =
                groupTrainingRepository.findByIdAndClubId(saved.getId(), clubId);

        assertTrue(loaded.isPresent());
        assertEquals(coachId, loaded.get().getCoachId());
        assertEquals(date, loaded.get().getScheduledDate());
        assertEquals(LocalTime.of(10, 0), loaded.get().getStartTime());
        assertEquals(LocalTime.of(11, 30), loaded.get().getEndTime());
        assertEquals("Intermediate", loaded.get().getLevel());
        assertEquals(GroupTraining.TrainingStatus.scheduled, loaded.get().getStatus());
    }

    @Test
    void shouldSaveAndReadGroupEnrollmentsMainAndReserve() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID mainPlayer = insertUser(clubId, "player", "p1");
        UUID reservePlayer1 = insertUser(clubId, "player", "r1");
        UUID reservePlayer2 = insertUser(clubId, "player", "r2");

        GroupTraining training = groupTrainingRepository.saveAndFlush(
                new GroupTraining(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(4),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0),
                        "Beginner"
                )
        );

        groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                training.getId(),
                mainPlayer,
                GroupEnrollment.EnrollmentStatus.main,
                null
        ));
        groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                training.getId(),
                reservePlayer2,
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        ));
        groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                training.getId(),
                reservePlayer1,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        ));

        assertEquals(
                1L,
                groupEnrollmentRepository.countByGroupTrainingIdAndStatus(
                        training.getId(),
                        GroupEnrollment.EnrollmentStatus.main
                )
        );

        List<GroupEnrollment> reserves =
                groupEnrollmentRepository.findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        training.getId(),
                        GroupEnrollment.EnrollmentStatus.reserve
                );

        assertEquals(2, reserves.size());
        assertEquals(reservePlayer1, reserves.get(0).getPlayerId());
        assertEquals(1, reserves.get(0).getQueuePosition());
        assertEquals(reservePlayer2, reserves.get(1).getPlayerId());
        assertEquals(2, reserves.get(1).getQueuePosition());
    }

    @Test
    void shouldSaveAndReadIndividualTrainingSlot() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        LocalDate date = LocalDate.now().plusDays(2);

        IndividualTrainingSlot saved = individualSlotRepository.saveAndFlush(
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(9, 0),
                        LocalTime.of(10, 0)
                )
        );

        assertNotNull(saved.getId());

        List<IndividualTrainingSlot> slots =
                individualSlotRepository.findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        date,
                        IndividualTrainingSlot.SlotStatus.available
                );

        assertEquals(1, slots.size());
        assertEquals(saved.getId(), slots.get(0).getId());
        assertEquals(IndividualTrainingSlot.SlotStatus.available, slots.get(0).getStatus());
    }

    @Test
    void shouldCreateAndCancelIndividualReservationAndAllowRebooking() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID player1 = insertUser(clubId, "player", "p1");
        UUID player2 = insertUser(clubId, "player", "p2");

        IndividualTrainingSlot slot = individualSlotRepository.saveAndFlush(
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(5),
                        LocalTime.of(16, 0),
                        LocalTime.of(17, 0)
                )
        );

        IndividualTrainingReservation reservation = individualReservationRepository.saveAndFlush(
                new IndividualTrainingReservation(slot.getId(), player1)
        );
        assertEquals(IndividualTrainingReservation.ReservationStatus.booked, reservation.getStatus());
        assertNull(reservation.getCancelledAt());

        reservation.cancel();
        individualReservationRepository.saveAndFlush(reservation);

        IndividualTrainingReservation reloaded =
                individualReservationRepository.findById(reservation.getId()).orElseThrow();
        assertEquals(IndividualTrainingReservation.ReservationStatus.cancelled, reloaded.getStatus());
        assertNotNull(reloaded.getCancelledAt());

        // Partial unique index must allow a new active reservation once the previous one is cancelled
        IndividualTrainingReservation secondReservation = individualReservationRepository.saveAndFlush(
                new IndividualTrainingReservation(slot.getId(), player2)
        );
        assertEquals(IndividualTrainingReservation.ReservationStatus.booked, secondReservation.getStatus());
        assertTrue(individualReservationRepository.existsBySlotIdAndStatus(
                slot.getId(),
                IndividualTrainingReservation.ReservationStatus.booked
        ));
    }

    @Test
    void shouldEnforceForeignKeyConstraints() {
        UUID clubId = insertClub("TC Test");
        UUID playerId = insertUser(clubId, "player", "p1");
        UUID nonExistentTrainingId = UUID.randomUUID();
        UUID nonExistentSlotId = UUID.randomUUID();

        assertThrows(DataIntegrityViolationException.class, () ->
                groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                        nonExistentTrainingId,
                        playerId,
                        GroupEnrollment.EnrollmentStatus.main,
                        null
                ))
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                individualReservationRepository.saveAndFlush(new IndividualTrainingReservation(
                        nonExistentSlotId,
                        playerId
                ))
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                groupTrainingRepository.saveAndFlush(new GroupTraining(
                        UUID.randomUUID(),
                        playerId,
                        LocalDate.now().plusDays(2),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "Open"
                ))
        );
    }

    @Test
    void shouldEnforcePartialUniqueIndexOnActiveGroupEnrollments() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "p1");

        GroupTraining training = groupTrainingRepository.saveAndFlush(
                new GroupTraining(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(3),
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0),
                        "All"
                )
        );

        GroupEnrollment first = groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                training.getId(),
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        ));

        // Second active enrollment (even as reserve) for same player + training must fail
        assertThrows(DataIntegrityViolationException.class, () ->
                groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                        training.getId(),
                        playerId,
                        GroupEnrollment.EnrollmentStatus.reserve,
                        1
                ))
        );

        // After cancellation, re-enrolling must succeed
        first.cancel();
        groupEnrollmentRepository.saveAndFlush(first);

        GroupEnrollment reEnrolled = groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                training.getId(),
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        ));
        assertTrue(groupEnrollmentRepository.existsByGroupTrainingIdAndPlayerIdAndStatusIn(
                training.getId(),
                playerId,
                Set.of(GroupEnrollment.EnrollmentStatus.main, GroupEnrollment.EnrollmentStatus.reserve)
        ));
        assertNotEquals(first.getId(), reEnrolled.getId());
    }

    @Test
    void shouldEnforcePartialUniqueIndexOnActiveIndividualReservations() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID player1 = insertUser(clubId, "player", "p1");
        UUID player2 = insertUser(clubId, "player", "p2");

        IndividualTrainingSlot slot = individualSlotRepository.saveAndFlush(
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(3),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                )
        );

        individualReservationRepository.saveAndFlush(
                new IndividualTrainingReservation(slot.getId(), player1)
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                individualReservationRepository.saveAndFlush(
                        new IndividualTrainingReservation(slot.getId(), player2)
                )
        );
    }

    @Test
    void shouldEnforceCheckConstraintsAtDatabaseLevel() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "p1");
        LocalDate date = LocalDate.now().plusDays(3);

        // Invalid time interval on group_trainings (end_time <= start_time)
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO group_trainings (club_id, coach_id, scheduled_date, start_time, end_time, level, status)
                        VALUES (?, ?, ?, '15:00', '14:00', 'Open', 'scheduled')
                        """, clubId, coachId, date)
        );

        // Invalid time interval on individual_training_slots (end_time == start_time)
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO individual_training_slots (club_id, coach_id, scheduled_date, start_time, end_time, status)
                        VALUES (?, ?, ?, '15:00', '15:00', 'available')
                        """, clubId, coachId, date)
        );

        // Invalid queue_position on group_enrollments (main with non-null queue_position)
        GroupTraining training = groupTrainingRepository.saveAndFlush(
                new GroupTraining(clubId, coachId, date, LocalTime.of(10, 0), LocalTime.of(11, 0), "Open")
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO group_enrollments (group_training_id, player_id, status, queue_position)
                        VALUES (?, ?, 'main', 1)
                        """, training.getId(), playerId)
        );
    }

    @Test
    void shouldRollbackTransactionOnError() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "p1");

        assertThrows(RuntimeException.class, () ->
                transactionTemplate.executeWithoutResult(status -> {
                    GroupTraining training = groupTrainingRepository.saveAndFlush(
                            new GroupTraining(
                                    clubId,
                                    coachId,
                                    LocalDate.now().plusDays(4),
                                    LocalTime.of(18, 0),
                                    LocalTime.of(19, 0),
                                    "Advanced"
                            )
                    );
                    groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                            training.getId(),
                            playerId,
                            GroupEnrollment.EnrollmentStatus.main,
                            null
                    ));
                    throw new RuntimeException("Simulated failure to trigger rollback");
                })
        );

        assertEquals(0L, groupTrainingRepository.count());
        assertEquals(0L, groupEnrollmentRepository.count());
    }
}
