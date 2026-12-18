package com.tennisclub.tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingService;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTraining;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingRepository;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TrainingConcurrencyIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final long TIMEOUT_SECONDS = 15;

    @Autowired
    private GroupTrainingService groupTrainingService;

    @Autowired
    private IndividualTrainingService individualTrainingService;

    @Autowired
    private GroupTrainingRepository groupTrainingRepository;

    @Autowired
    private GroupEnrollmentRepository groupEnrollmentRepository;

    @Autowired
    private IndividualTrainingRepository individualTrainingRepository;

    @Test
    void test1_concurrentDoubleIndividualBooking_allowsOnlyOneActiveReservation() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID player1 = insertUser(clubId, "player", "p1");
        UUID player2 = insertUser(clubId, "player", "p2");

        IndividualTraining slot = individualTrainingService.createSlot(
                clubId,
                coachId,
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> individualTrainingService.bookSlot(clubId, slot.getId(), player1),
                () -> individualTrainingService.bookSlot(clubId, slot.getId(), player2)
        ));

        assertEquals(1, result.successCount(), "Exactly one player should succeed in booking the slot");
        assertEquals(1, result.failureCount(), "The second concurrent booking must fail");

        IndividualTraining reloadedSlot =
                individualTrainingRepository.findById(slot.getId()).orElseThrow();
        assertEquals(IndividualTraining.TrainingStatus.booked, reloadedSlot.getStatus());
        assertTrue(
                List.of(player1, player2).contains(reloadedSlot.getPlayerId()),
                "The slot must belong to the player whose booking succeeded"
        );

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM individual_trainings WHERE status = 'booked' AND player_id IS NOT NULL",
                Integer.class
        ), "Exactly one booked individual training must exist in PostgreSQL");
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM email_notifications WHERE event_type = 'INDIVIDUAL_BOOKED' AND user_id = ?",
                Integer.class,
                reloadedSlot.getPlayerId()
        ), "Only the winning player is notified");
    }

    @Test
    void test2_concurrentEnrollmentForLastMainSpot_keepsCapacityAtFourMainAndOneReserve() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID p1 = insertUser(clubId, "player", "p1");
        UUID p2 = insertUser(clubId, "player", "p2");
        UUID p3 = insertUser(clubId, "player", "p3");
        UUID p4 = insertUser(clubId, "player", "p4");
        UUID p5 = insertUser(clubId, "player", "p5");

        GroupTraining training = groupTrainingService.createGroupTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(4),
                LocalTime.of(17, 0),
                LocalTime.of(18, 30),
                "Intermediate"
        );

        groupTrainingService.enrollPlayer(clubId, training.getId(), p1);
        groupTrainingService.enrollPlayer(clubId, training.getId(), p2);
        groupTrainingService.enrollPlayer(clubId, training.getId(), p3);

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> groupTrainingService.enrollPlayer(clubId, training.getId(), p4),
                () -> groupTrainingService.enrollPlayer(clubId, training.getId(), p5)
        ));

        assertEquals(2, result.successCount(), "Both enrollments should succeed (4th main + 1st reserve)");
        assertEquals(0, result.failureCount());

        long mainCount = groupEnrollmentRepository.countByGroupTrainingIdAndStatus(
                training.getId(),
                GroupEnrollment.EnrollmentStatus.main
        );
        List<GroupEnrollment> reserves =
                groupEnrollmentRepository.findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        training.getId(),
                        GroupEnrollment.EnrollmentStatus.reserve
                );

        assertEquals(4L, mainCount, "Main capacity must never exceed 4");
        assertEquals(1, reserves.size(), "Second concurrent player must be placed as reserve");
        assertEquals(1, reserves.get(0).getQueuePosition());
    }

    @Test
    void test3_concurrentOverlappingPlayerReservations_preventsConflictingActiveBookings() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coach1 = insertUser(clubId, "coach", "coach1");
        UUID coach2 = insertUser(clubId, "coach", "coach2");
        UUID player = insertUser(clubId, "player", "player");
        LocalDate date = LocalDate.now().plusDays(5);

        GroupTraining groupTraining = groupTrainingService.createGroupTraining(
                clubId,
                coach1,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "All"
        );

        IndividualTraining slot = individualTrainingService.createSlot(
                clubId,
                coach2,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> groupTrainingService.enrollPlayer(clubId, groupTraining.getId(), player),
                () -> individualTrainingService.bookSlot(clubId, slot.getId(), player)
        ));

        assertEquals(1, result.successCount(), "Only one overlapping active booking should succeed");
        assertEquals(1, result.failureCount(), "The conflicting booking must be rejected");

        boolean hasMainGroup = !groupEnrollmentRepository.findByPlayerIdAndStatus(
                player,
                GroupEnrollment.EnrollmentStatus.main
        ).isEmpty();
        boolean hasIndividual = !individualTrainingRepository.findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                clubId,
                player,
                date,
                IndividualTraining.TrainingStatus.booked
        ).isEmpty();

        assertTrue(hasMainGroup ^ hasIndividual,
                "Player must have exactly one of the two overlapping active bookings, never both");
    }

    @Test
    void test4_concurrentCoachScheduleConflict_createsOnlyOneActiveTraining() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coachId = insertUser(clubId, "coach", "coach");
        LocalDate date = LocalDate.now().plusDays(6);

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> groupTrainingService.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 30),
                        "Advanced"
                ),
                () -> individualTrainingService.createSlot(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(15, 0),
                        LocalTime.of(16, 0)
                )
        ));

        assertEquals(1, result.successCount(), "Only one conflicting coach session should be created");
        assertEquals(1, result.failureCount(), "The overlapping session creation must fail");

        long scheduledGroups = groupTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                        clubId,
                        coachId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                ).size();
        long activeSlots = individualTrainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        date,
                        List.of(
                                IndividualTraining.TrainingStatus.available,
                                IndividualTraining.TrainingStatus.booked
                        )
                ).size();

        assertEquals(1L, scheduledGroups + activeSlots,
                "Coach must have exactly one active training/slot in the overlapping period");
    }

    @Test
    void test5_concurrentReservePromotionAndIndividualBooking_doesNotCreatePlayerConflict() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coach1 = insertUser(clubId, "coach", "coach1");
        UUID coach2 = insertUser(clubId, "coach", "coach2");
        LocalDate date = LocalDate.now().plusDays(7);

        UUID p1 = insertUser(clubId, "player", "p1");
        UUID p2 = insertUser(clubId, "player", "p2");
        UUID p3 = insertUser(clubId, "player", "p3");
        UUID p4 = insertUser(clubId, "player", "p4");
        UUID reservePlayer = insertUser(clubId, "player", "reserve");

        GroupTraining training = groupTrainingService.createGroupTraining(
                clubId,
                coach1,
                date,
                LocalTime.of(18, 0),
                LocalTime.of(19, 30),
                "Intermediate"
        );
        groupTrainingService.enrollPlayer(clubId, training.getId(), p1);
        groupTrainingService.enrollPlayer(clubId, training.getId(), p2);
        groupTrainingService.enrollPlayer(clubId, training.getId(), p3);
        groupTrainingService.enrollPlayer(clubId, training.getId(), p4);
        groupTrainingService.enrollPlayer(clubId, training.getId(), reservePlayer);

        IndividualTraining overlappingSlot = individualTrainingService.createSlot(
                clubId,
                coach2,
                date,
                LocalTime.of(18, 30),
                LocalTime.of(19, 30)
        );

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> groupTrainingService.cancelEnrollment(clubId, training.getId(), p1),
                () -> individualTrainingService.bookSlot(clubId, overlappingSlot.getId(), reservePlayer)
        ));

        assertTrue(result.successCount() >= 1, "At least the cancellation must succeed");

        boolean reservePromotedToMain = !groupEnrollmentRepository.findByPlayerIdAndStatus(
                reservePlayer,
                GroupEnrollment.EnrollmentStatus.main
        ).isEmpty();
        boolean reserveBookedIndividual = !individualTrainingRepository.findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                clubId,
                reservePlayer,
                date,
                IndividualTraining.TrainingStatus.booked
        ).isEmpty();

        assertFalse(
                reservePromotedToMain && reserveBookedIndividual,
                "Reserve player must NEVER end up with both a promoted main group spot and an overlapping individual booking"
        );
    }

    @Test
    void test6_concurrentOverlappingIndividualBookingsBySamePlayer_allowsOnlyOne() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coach1 = insertUser(clubId, "coach", "coach1");
        UUID coach2 = insertUser(clubId, "coach", "coach2");
        UUID player = insertUser(clubId, "player", "player");
        LocalDate date = LocalDate.now().plusDays(8);

        IndividualTraining first = individualTrainingService.createSlot(
                clubId,
                coach1,
                date,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0)
        );
        IndividualTraining second = individualTrainingService.createSlot(
                clubId,
                coach2,
                date,
                LocalTime.of(9, 30),
                LocalTime.of(10, 30)
        );

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> individualTrainingService.bookSlot(clubId, first.getId(), player),
                () -> individualTrainingService.bookSlot(clubId, second.getId(), player)
        ));

        assertEquals(1, result.successCount(), "Only one of two overlapping slots may be booked by the same player");
        assertEquals(1, result.failureCount());
        assertEquals(1, individualTrainingRepository.findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                clubId,
                player,
                date,
                IndividualTraining.TrainingStatus.booked
        ).size());
    }

    private ConcurrentRunResult runConcurrently(List<Callable<?>> tasks) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch readyLatch = new CountDownLatch(tasks.size());
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(tasks.size());

        AtomicInteger successes = new AtomicInteger();
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());

        try {
            for (Callable<?> task : tasks) {
                executor.submit(() -> {
                    readyLatch.countDown();
                    try {
                        startLatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                        task.call();
                        successes.incrementAndGet();
                    } catch (Throwable t) {
                        failures.add(t);
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            assertTrue(
                    readyLatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                    "Worker threads failed to become ready in time"
            );
            startLatch.countDown();

            boolean completed = doneLatch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertTrue(
                    completed,
                    "Concurrent tasks timed out after " + TIMEOUT_SECONDS + "s — possible deadlock or blocking lock"
            );
        } finally {
            executor.shutdownNow();
        }

        return new ConcurrentRunResult(successes.get(), failures.size(), failures);
    }

    private record ConcurrentRunResult(int successCount, int failureCount, List<Throwable> failures) {
    }
}
