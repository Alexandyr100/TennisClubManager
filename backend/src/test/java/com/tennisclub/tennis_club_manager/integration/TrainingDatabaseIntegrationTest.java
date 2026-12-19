package com.tennisclub.tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTraining;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingRepository;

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
    private IndividualTrainingRepository individualTrainingRepository;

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
    void shouldSaveAndReadIndividualTraining() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        LocalDate date = LocalDate.now().plusDays(2);

        IndividualTraining saved = individualTrainingRepository.saveAndFlush(
                new IndividualTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(9, 0),
                        LocalTime.of(10, 0)
                )
        );

        assertNotNull(saved.getId());

        List<IndividualTraining> slots =
                individualTrainingRepository.findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        date,
                        IndividualTraining.TrainingStatus.available
                );

        assertEquals(1, slots.size());
        assertEquals(saved.getId(), slots.get(0).getId());
        assertEquals(IndividualTraining.TrainingStatus.available, slots.get(0).getStatus());
        assertNull(slots.get(0).getPlayerId());
        assertNotNull(slots.get(0).getCreatedAt());
        assertEquals("available", jdbcTemplate.queryForObject(
                "SELECT status::text FROM individual_trainings WHERE id = ?", String.class, saved.getId()));
    }

    @Test
    void shouldBookReleaseAndRebookIndividualTrainingInOneRow() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID player1 = insertUser(clubId, "player", "p1");
        UUID player2 = insertUser(clubId, "player", "p2");
        LocalDate date = LocalDate.now().plusDays(5);

        IndividualTraining training = individualTrainingRepository.saveAndFlush(
                new IndividualTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(16, 0),
                        LocalTime.of(17, 0)
                )
        );

        training.book(player1);
        training = individualTrainingRepository.saveAndFlush(training);

        IndividualTraining booked = individualTrainingRepository.findById(training.getId()).orElseThrow();
        assertEquals(IndividualTraining.TrainingStatus.booked, booked.getStatus());
        assertEquals(player1, booked.getPlayerId());

        booked.release();
        individualTrainingRepository.saveAndFlush(booked);

        IndividualTraining released = individualTrainingRepository.findById(training.getId()).orElseThrow();
        assertEquals(IndividualTraining.TrainingStatus.available, released.getStatus());
        assertNull(released.getPlayerId());

        released.book(player2);
        individualTrainingRepository.saveAndFlush(released);

        assertEquals(1, individualTrainingRepository.findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                clubId,
                player2,
                date,
                IndividualTraining.TrainingStatus.booked
        ).size());
        assertTrue(individualTrainingRepository.findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                clubId,
                player1,
                date,
                IndividualTraining.TrainingStatus.booked
        ).isEmpty());
        assertEquals(1L, individualTrainingRepository.count());
    }

    @Test
    void shouldSoftDeleteIndividualTraining() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTraining training = individualTrainingRepository.saveAndFlush(
                new IndividualTraining(
                        clubId,
                        coachId,
                        LocalDate.now().plusDays(5),
                        LocalTime.of(8, 0),
                        LocalTime.of(9, 0)
                )
        );

        training.cancel();
        individualTrainingRepository.saveAndFlush(training);

        assertEquals("cancelled", jdbcTemplate.queryForObject(
                "SELECT status::text FROM individual_trainings WHERE id = ?", String.class, training.getId()));
        assertEquals(1L, individualTrainingRepository.count());
    }

    @Test
    void shouldEnforceForeignKeyConstraints() {
        UUID clubId = insertClub("TC Test");
        UUID playerId = insertUser(clubId, "player", "p1");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID nonExistentTrainingId = UUID.randomUUID();

        assertThrows(DataIntegrityViolationException.class, () ->
                groupEnrollmentRepository.saveAndFlush(new GroupEnrollment(
                        nonExistentTrainingId,
                        playerId,
                        GroupEnrollment.EnrollmentStatus.main,
                        null
                ))
        );

        IndividualTraining withUnknownPlayer = new IndividualTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(2),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
        withUnknownPlayer.book(UUID.randomUUID());
        assertThrows(DataIntegrityViolationException.class, () ->
                individualTrainingRepository.saveAndFlush(withUnknownPlayer)
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                individualTrainingRepository.saveAndFlush(new IndividualTraining(
                        clubId,
                        UUID.randomUUID(),
                        LocalDate.now().plusDays(2),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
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
    void shouldKeepPlayerConsistentWithIndividualTrainingStatus() {
        UUID clubId = insertClub("TC Test");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "p1");
        LocalDate date = LocalDate.now().plusDays(3);

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO individual_trainings (club_id, coach_id, player_id, scheduled_date, start_time, end_time, status)
                        VALUES (?, ?, NULL, ?, '10:00', '11:00', 'booked')
                        """, clubId, coachId, date)
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO individual_trainings (club_id, coach_id, player_id, scheduled_date, start_time, end_time, status)
                        VALUES (?, ?, ?, ?, '10:00', '11:00', 'available')
                        """, clubId, coachId, playerId, date)
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO individual_trainings (club_id, coach_id, player_id, scheduled_date, start_time, end_time, status)
                        VALUES (?, ?, ?, ?, '10:00', '11:00', 'cancelled')
                        """, clubId, coachId, playerId, date)
        );

        assertEquals(0L, individualTrainingRepository.count());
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

        // Invalid time interval on individual_trainings (end_time == start_time)
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("""
                        INSERT INTO individual_trainings (club_id, coach_id, scheduled_date, start_time, end_time, status)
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
