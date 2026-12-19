package tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tennis_club_manager.training.group.GroupEnrollment;
import tennis_club_manager.training.group.GroupEnrollmentRepository;
import tennis_club_manager.training.group.GroupTraining;
import tennis_club_manager.training.group.GroupTrainingRepository;
import tennis_club_manager.training.group.GroupTrainingService;
import tennis_club_manager.training.individual.IndividualTrainingReservation;
import tennis_club_manager.training.individual.IndividualTrainingReservationRepository;
import tennis_club_manager.training.individual.IndividualTrainingService;
import tennis_club_manager.training.individual.IndividualTrainingSlot;
import tennis_club_manager.training.individual.IndividualTrainingSlotRepository;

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

import static org.junit.jupiter.api.Assertions.assertThrows;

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
    private IndividualTrainingSlotRepository individualSlotRepository;

    @Autowired
    private IndividualTrainingReservationRepository individualReservationRepository;

    // Test 1 — Double individual reservation on the same slot
    @Test
    void test1_concurrentDoubleIndividualBooking_allowsOnlyOneActiveReservation() throws Exception {
        UUID clubId = insertClub("TC Concurrency");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID player1 = insertUser(clubId, "player", "p1");
        UUID player2 = insertUser(clubId, "player", "p2");

        IndividualTrainingSlot slot = individualTrainingService.createSlot(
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

        IndividualTrainingSlot reloadedSlot =
                individualSlotRepository.findById(slot.getId()).orElseThrow();
        assertEquals(IndividualTrainingSlot.SlotStatus.booked, reloadedSlot.getStatus());

        List<IndividualTrainingReservation> activeReservations =
                individualReservationRepository.findAll().stream()
                        .filter(r -> r.getSlotId().equals(slot.getId())
                                && r.getStatus() == IndividualTrainingReservation.ReservationStatus.booked)
                        .toList();
        assertEquals(1, activeReservations.size(), "Exactly one active reservation must exist in PostgreSQL");
    }

    // Test 2 — Last main spot in group training (3 main -> 2 concurrent enrollments -> 4 main + 1 reserve)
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
        assertEquals(1, reserves.getFirst().getQueuePosition());
    }

    // Test 3 — Overlapping reservations for the same player (individual + group)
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

        IndividualTrainingSlot slot = individualTrainingService.createSlot(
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
        boolean hasIndividual = !individualReservationRepository.findByPlayerIdAndStatus(
                player,
                IndividualTrainingReservation.ReservationStatus.booked
        ).isEmpty();

        assertTrue(hasMainGroup ^ hasIndividual,
                "Player must have exactly one of the two overlapping active bookings, never both");
    }

    // Test 4 — Coach schedule conflict (concurrent group training + individual slot creation)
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
        long activeSlots = individualSlotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                        clubId,
                        coachId,
                        date,
                        List.of(
                                IndividualTrainingSlot.SlotStatus.available,
                                IndividualTrainingSlot.SlotStatus.booked
                        )
                ).size();

        assertEquals(1L, scheduledGroups + activeSlots,
                "Coach must have exactly one active training/slot in the overlapping period");
    }

    // Test 5 — Reserve auto-promotion vs. concurrent individual booking by the reserve player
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

        IndividualTrainingSlot overlappingSlot = individualTrainingService.createSlot(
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
        boolean reserveBookedIndividual = !individualReservationRepository.findByPlayerIdAndStatus(
                reservePlayer,
                IndividualTrainingReservation.ReservationStatus.booked
        ).isEmpty();

        assertFalse(
                reservePromotedToMain && reserveBookedIndividual,
                "Reserve player must NEVER end up with both a promoted main group spot and an overlapping individual booking"
        );
    }


    @Test
    void test6_concurrentGroupUpdateAndIndividualBooking_preventsPlayerConflict()
            throws Exception {

        UUID clubId = insertClub("TC Group Update Race");
        UUID groupCoach = insertUser(clubId, "coach", "groupCoach");
        UUID individualCoach = insertUser(clubId, "coach", "individualCoach");
        UUID playerId = insertUser(clubId, "player", "player");

        LocalDate date = LocalDate.now().plusDays(8);

        GroupTraining training = groupTrainingService.createGroupTraining(
                clubId,
                groupCoach,
                date,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                "Intermediate"
        );

        groupTrainingService.enrollPlayer(
                clubId,
                training.getId(),
                playerId
        );

        IndividualTrainingSlot slot = individualTrainingService.createSlot(
                clubId,
                individualCoach,
                date,
                LocalTime.of(15, 30),
                LocalTime.of(16, 30)
        );

        ConcurrentRunResult result = runConcurrently(List.of(
                () -> groupTrainingService.updateGroupTraining(
                        clubId,
                        training.getId(),
                        groupCoach,
                        date,
                        LocalTime.of(15, 0),
                        LocalTime.of(16, 0),
                        "Intermediate"
                ),
                () -> individualTrainingService.bookSlot(
                        clubId,
                        slot.getId(),
                        playerId
                )
        ));

        assertEquals(
                1,
                result.successCount(),
                "Exactly one conflicting operation must succeed"
        );

        assertEquals(
                1,
                result.failureCount(),
                "The other operation must be rejected"
        );

        GroupTraining updatedTraining = groupTrainingRepository
                .findById(training.getId())
                .orElseThrow();

        boolean groupWasMoved =
                updatedTraining.getStartTime().equals(LocalTime.of(15, 0))
                        && updatedTraining.getEndTime().equals(LocalTime.of(16, 0));

        boolean hasActiveIndividualBooking =
                individualReservationRepository
                        .findByPlayerIdAndStatus(
                                playerId,
                                IndividualTrainingReservation
                                        .ReservationStatus.booked
                        )
                        .stream()
                        .anyMatch(reservation ->
                                reservation.getSlotId().equals(slot.getId())
                        );

        assertFalse(
                groupWasMoved && hasActiveIndividualBooking,
                "Player must never have overlapping group and individual trainings"
        );

        assertTrue(
                groupWasMoved || hasActiveIndividualBooking,
                "Exactly one operation must be persisted"
        );
    }

    private ConcurrentRunResult runConcurrently(List<Callable<?>> tasks) throws Exception {
        ExecutorService executor = Executors.
                newFixedThreadPool(tasks.size());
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

    @Test
    void test7_cannotCreateGroupTrainingWithCoachFromAnotherClub() {
        UUID firstClubId = insertClub("TC Coach Validation A");
        UUID secondClubId = insertClub("TC Coach Validation B");

        UUID coachId = insertUser(
                secondClubId,
                "coach",
                "foreignCoach"
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> groupTrainingService.createGroupTraining(
                        firstClubId,
                        coachId,
                        LocalDate.now().plusDays(10),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Coach not found in this club",
                exception.getMessage()
        );
    }

    @Test
    void test8_cannotCreateGroupTrainingWithPlayerAsCoach() {
        UUID clubId = insertClub("TC Coach Role Validation");

        UUID playerId = insertUser(
                clubId,
                "player",
                "notACoach"
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> groupTrainingService.createGroupTraining(
                        clubId,
                        playerId,
                        LocalDate.now().plusDays(10),
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0),
                        "BEGINNER"
                )
        );

        assertEquals(
                "Selected user is not a coach",
                exception.getMessage()
        );
    }

    @Test
    void test9_cannotUpdateGroupTrainingWithCoachFromAnotherClub() {
        UUID clubId = insertClub("TC Coach Update A");
        UUID otherClubId = insertClub("TC Coach Update B");

        UUID originalCoachId = insertUser(
                clubId, "coach", "originalCoach"
        );

        UUID foreignCoachId = insertUser(
                otherClubId, "coach", "foreignUpdateCoach"
        );

        LocalDate date = LocalDate.now().plusDays(12);

        GroupTraining training =
                groupTrainingService.createGroupTraining(
                        clubId,
                        originalCoachId,
                        date,
                        LocalTime.of(9, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> groupTrainingService.updateGroupTraining(
                        clubId,
                        training.getId(),
                        foreignCoachId,
                        date,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0),
                        "INTERMEDIATE"
                )
        );

        assertEquals(
                "Coach not found in this club",
                exception.getMessage()
        );

        GroupTraining unchanged = groupTrainingRepository
                .findByIdAndClubId(training.getId(), clubId)
                .orElseThrow();

        assertEquals(originalCoachId, unchanged.getCoachId());
        assertEquals(LocalTime.of(9, 0), unchanged.getStartTime());
    }

    @Test
    void test10_cannotUpdateGroupTrainingWithPlayerAsCoach() {
        UUID clubId = insertClub("TC Coach Update Role");

        UUID coachId = insertUser(
                clubId, "coach", "validUpdateCoach"
        );

        UUID playerId = insertUser(
                clubId, "player", "invalidUpdateCoach"
        );

        LocalDate date = LocalDate.now().plusDays(13);

        GroupTraining training =
                groupTrainingService.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> groupTrainingService.updateGroupTraining(
                        clubId,
                        training.getId(),
                        playerId,
                        date,
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0),
                        "INTERMEDIATE"
                )
        );

        assertEquals(
                "Selected user is not a coach",
                exception.getMessage()
        );

        GroupTraining unchanged = groupTrainingRepository
                .findByIdAndClubId(training.getId(), clubId)
                .orElseThrow();

        assertEquals(coachId, unchanged.getCoachId());
        assertEquals(LocalTime.of(10, 0), unchanged.getStartTime());
    }

    @Test
    void test11_groupTrainingDateRangeFiltering() {
        UUID clubId = insertClub("TC Listing Range A");
        UUID otherClubId = insertClub("TC Listing Range B");

        UUID coachId = insertUser(
                clubId, "coach", "rangeCoach"
        );

        UUID otherCoachId = insertUser(
                otherClubId, "coach", "otherRangeCoach"
        );

        LocalDate startDate = LocalDate.now().plusDays(20);
        LocalDate endDate = startDate.plusDays(5);

        GroupTraining firstTraining =
                groupTrainingService.createGroupTraining(
                        clubId,
                        coachId,
                        startDate,
                        LocalTime.of(9, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                );

        GroupTraining lastTraining =
                groupTrainingService.createGroupTraining(
                        clubId,
                        coachId,
                        endDate,
                        LocalTime.of(15, 0),
                        LocalTime.of(16, 0),
                        "INTERMEDIATE"
                );

        groupTrainingService.createGroupTraining(
                        clubId,
                        coachId,
                        startDate.minusDays(1),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
        );

         groupTrainingService.createGroupTraining(
                clubId,
                coachId,
                endDate.plusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );

        GroupTraining cancelledTraining =
                groupTrainingService.createGroupTraining(
                 clubId,
                 coachId,
                 startDate.plusDays(2),
                 LocalTime.of(11, 0),
                 LocalTime.of(12, 0),
                 "BEGINNER"
                );

        groupTrainingService.cancelGroupTraining(
                clubId,
                cancelledTraining.getId()
        );


        GroupTraining savedCancelledTraining =
                groupTrainingRepository.findByIdAndClubId(
                        cancelledTraining.getId(),
                        clubId
                ).orElseThrow();

        assertEquals(
                GroupTraining.TrainingStatus.cancelled,
                savedCancelledTraining.getStatus(),
                "Cancelled training must have cancelled status in the database"
        );

        groupTrainingService.createGroupTraining(
                otherClubId,
                otherCoachId,
                startDate.plusDays(3),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );

        var result =
                groupTrainingService
                        .getDetailedScheduledTrainingsByDateRange(
                                clubId,
                                startDate,
                                endDate
                        );

        assertEquals(2, result.size());

        assertEquals(
                firstTraining.getId(),
                result.get(0).id()
        );

        assertEquals(
                lastTraining.getId(),
                result.get(1).id()
        );

        assertTrue(result.stream().allMatch(
                training -> clubId.equals(training.clubId())
        ));

        assertTrue(result.stream().allMatch(
                training ->
                        training.status()
                                == GroupTraining.TrainingStatus.scheduled
        ));

        assertNotNull(result.getFirst().coachFirstName());
        assertNotNull(result.getFirst().coachLastName());

        assertEquals(0L, result.getFirst().mainPlayersCount());
        assertEquals(0L, result.getFirst().reservePlayersCount());
    }

    @Test
    void test12_concurrentIndividualSlotUpdateAndBooking_keepsConsistentState()
            throws Exception {

        UUID clubId = insertClub("TC Update Booking Race");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        LocalDate date = LocalDate.now().plusDays(12);

        IndividualTrainingSlot slot =
                individualTrainingService.createSlot(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        UUID slotId = slot.getId();

        ConcurrentRunResult result = runConcurrently(List.of(

                () -> individualTrainingService.updateSlot(
                        clubId,
                        coachId,
                        slotId,
                        date,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                ),

                () -> individualTrainingService.bookSlot(
                        clubId,
                        slotId,
                        playerId
                )
        ));

        assertTrue(
                result.successCount() >= 1,
                "At least the booking must succeed"
        );

        assertEquals(
                2,
                result.successCount() + result.failureCount(),
                "Both concurrent operations must finish"
        );

        IndividualTrainingSlot savedSlot =
                individualSlotRepository.findById(slotId)
                        .orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                savedSlot.getStatus()
        );

        IndividualTrainingReservation reservation =
                individualReservationRepository.findBySlotIdAndStatus(
                        slotId,
                        IndividualTrainingReservation.ReservationStatus.booked
                ).orElseThrow();

        assertEquals(playerId, reservation.getPlayerId());

        boolean updatedFirst =
                savedSlot.getStartTime().equals(LocalTime.of(14, 0));

        boolean bookedFirst =
                savedSlot.getStartTime().equals(LocalTime.of(10, 0));

        assertTrue(
                updatedFirst || bookedFirst,
                "The slot must retain either its original or updated schedule"
        );

        if (updatedFirst) {

            assertEquals(
                    LocalTime.of(15, 0),
                    savedSlot.getEndTime()
            );

            assertEquals(2, result.successCount());
            assertEquals(0, result.failureCount());

        } else {

            assertEquals(
                    LocalTime.of(11, 0),
                    savedSlot.getEndTime()
            );

            assertEquals(1, result.successCount());
            assertEquals(1, result.failureCount());
        }
    }

    @Test
    void test13_concurrentIndividualUpdateAndGroupCreation_preventsCoachConflict()
            throws Exception {

        UUID clubId = insertClub("TC Update Group Race");
        UUID coachId = insertUser(clubId, "coach", "coach");

        LocalDate date = LocalDate.now().plusDays(13);

        IndividualTrainingSlot slot =
                individualTrainingService.createSlot(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        ConcurrentRunResult result = runConcurrently(List.of(

                () -> individualTrainingService.updateSlot(
                        clubId,
                        coachId,
                        slot.getId(),
                        date,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                ),

                () -> groupTrainingService.createGroupTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(14, 30),
                        LocalTime.of(15, 30),
                        "Intermediate"
                )
        ));

        assertEquals(
                1,
                result.successCount(),
                "Only one conflicting operation should succeed"
        );

        assertEquals(
                1,
                result.failureCount(),
                "The other operation must be rejected"
        );

        IndividualTrainingSlot savedSlot =
                individualSlotRepository.findById(slot.getId())
                        .orElseThrow();

        List<GroupTraining> scheduledGroups =
                groupTrainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                                clubId,
                                coachId,
                                date,
                                GroupTraining.TrainingStatus.scheduled
                        );

        if (savedSlot.getStartTime().equals(LocalTime.of(14, 0))) {

            assertEquals(
                    LocalTime.of(15, 0),
                    savedSlot.getEndTime()
            );

            assertTrue(
                    scheduledGroups.isEmpty(),
                    "Overlapping group training must not be created"
            );

        } else {

            assertEquals(
                    LocalTime.of(10, 0),
                    savedSlot.getStartTime()
            );

            assertEquals(
                    LocalTime.of(11, 0),
                    savedSlot.getEndTime()
            );

            assertEquals(
                    1,
                    scheduledGroups.size(),
                    "Exactly one group training should exist"
            );

            GroupTraining group = scheduledGroups.getFirst();

            assertEquals(
                    LocalTime.of(14, 30),
                    group.getStartTime()
            );

            assertEquals(
                    LocalTime.of(15, 30),
                    group.getEndTime()
            );
        }

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                savedSlot.getStatus()
        );
    }

    @Test
    void test14_concurrentCoachAndPlayerCancellation_keepsConsistentState()
            throws Exception {

        UUID clubId = insertClub("TC Cancellation Race");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        LocalDate date = LocalDate.now().plusDays(14);

        IndividualTrainingSlot slot =
                individualTrainingService.createSlot(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingReservation reservation =
                individualTrainingService.bookSlot(
                        clubId,
                        slot.getId(),
                        playerId
                );

        UUID slotId = slot.getId();
        UUID reservationId = reservation.getId();

        ConcurrentRunResult result = runConcurrently(List.of(

                () -> individualTrainingService.cancelReservation(
                        clubId,
                        slotId,
                        playerId
                ),

                () -> individualTrainingService.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        ));

        assertEquals(
                1,
                result.successCount(),
                "Exactly one cancellation must succeed"
        );

        assertEquals(
                1,
                result.failureCount(),
                "The second cancellation must be rejected"
        );

        IndividualTrainingSlot savedSlot =
                individualSlotRepository.findById(slotId)
                        .orElseThrow();

        IndividualTrainingReservation savedReservation =
                individualReservationRepository.findById(reservationId)
                        .orElseThrow();

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                savedReservation.getStatus()
        );

        assertNotNull(
                savedReservation.getCancelledAt(),
                "Cancellation timestamp must be recorded"
        );

        assertTrue(
                individualReservationRepository.findBySlotIdAndStatus(
                        slotId,
                        IndividualTrainingReservation.ReservationStatus.booked
                ).isEmpty()
        );

        assertTrue(
                savedSlot.getStatus()
                        == IndividualTrainingSlot.SlotStatus.available
                        ||
                        savedSlot.getStatus()
                                == IndividualTrainingSlot.SlotStatus.cancelled,
                "Slot must be available or cancelled"
        );

        assertEquals(playerId, savedReservation.getPlayerId());
        assertEquals(slotId, savedReservation.getSlotId());
        assertNotNull(savedReservation.getBookedAt());
    }

}
