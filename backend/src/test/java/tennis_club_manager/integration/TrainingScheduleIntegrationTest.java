package tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import tennis_club_manager.training.individual.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TrainingScheduleIntegrationTest
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private IndividualTrainingService individualTrainingService;

    @Autowired
    private MyIndividualTrainingReservationService reservationService;

    @Autowired
    private CoachScheduleService coachScheduleService;

    @Autowired
    private IndividualTrainingSlotRepository slotRepository;

    @Autowired
    private IndividualTrainingReservationRepository reservationRepository;

    @Test
    void shouldReturnOnlyOwnReservationsFromOwnClub() {

        UUID club1 = insertClub("Club 1");
        UUID club2 = insertClub("Club 2");

        UUID coach1 = insertUser(club1, "coach", "coach1");
        UUID coach2 = insertUser(club2, "coach", "coach2");

        UUID player1 = insertUser(club1, "player", "player1");
        UUID player2 = insertUser(club1, "player", "player2");
        UUID player3 = insertUser(club2, "player", "player3");

        LocalDate date = LocalDate.now().plusDays(5);

        IndividualTrainingSlot slot1 =
                individualTrainingService.createSlot(
                        club1, coach1, date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingSlot slot2 =
                individualTrainingService.createSlot(
                        club1, coach1, date,
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0)
                );

        IndividualTrainingSlot slot3 =
                individualTrainingService.createSlot(
                        club2, coach2, date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingReservation ownReservation =
                individualTrainingService.bookSlot(
                        club1, slot1.getId(), player1
                );

        individualTrainingService.bookSlot(
                club1, slot2.getId(), player2
        );

        individualTrainingService.bookSlot(
                club2, slot3.getId(), player3
        );

        List<MyIndividualTrainingReservationResponse> result =
                reservationService.getMyReservations(
                        club1, player1
                );

        assertEquals(1, result.size());

        assertEquals(
                ownReservation.getId(),
                result.getFirst().reservationId()
        );

        assertEquals(
                slot1.getId(),
                result.getFirst().slotId()
        );

        assertEquals(
                coach1,
                result.getFirst().coachId()
        );
    }

    @Test
    void shouldReturnBookedCancelledAndPastReservations() {

        UUID clubId = insertClub("Reservations Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        IndividualTrainingSlot activeSlot =
                individualTrainingService.createSlot(
                        clubId, coachId,
                        LocalDate.now().plusDays(4),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingSlot cancelledSlot =
                individualTrainingService.createSlot(
                        clubId, coachId,
                        LocalDate.now().plusDays(5),
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0)
                );

        individualTrainingService.bookSlot(
                clubId, activeSlot.getId(), playerId
        );

        individualTrainingService.bookSlot(
                clubId, cancelledSlot.getId(), playerId
        );

        individualTrainingService.cancelReservation(
                clubId, cancelledSlot.getId(), playerId
        );

        IndividualTrainingSlot pastSlot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().minusDays(2),
                        LocalTime.of(9, 0),
                        LocalTime.of(10, 0)
                );

        pastSlot.book();
        pastSlot = slotRepository.saveAndFlush(pastSlot);

        reservationRepository.saveAndFlush(
                new IndividualTrainingReservation(
                        pastSlot.getId(),
                        playerId
                )
        );

        List<MyIndividualTrainingReservationResponse> result =
                reservationService.getMyReservations(
                        clubId, playerId
                );

        assertEquals(3, result.size());

        UUID activeSlotId = activeSlot.getId();
        UUID cancelledSlotId = cancelledSlot.getId();
        UUID pastSlotId = pastSlot.getId();

        assertTrue(result.stream().anyMatch(r ->
                r.slotId().equals(activeSlotId)
                        && r.status()
                        == IndividualTrainingReservation
                        .ReservationStatus.booked
        ));

        assertTrue(result.stream().anyMatch(r ->
                r.slotId().equals(cancelledSlotId)
                        && r.status()
                        == IndividualTrainingReservation
                        .ReservationStatus.cancelled
                        && r.cancelledAt() != null
        ));

        assertTrue(result.stream().anyMatch(r ->
                r.slotId().equals(pastSlotId)
                        && r.scheduledDate()
                        .isBefore(LocalDate.now())
        ));
    }

    @Test
    void shouldReturnOnlyOwnCoachScheduleWithBookingDetails() {

        UUID club1 = insertClub("Schedule Club 1");
        UUID club2 = insertClub("Schedule Club 2");

        UUID coach1 = insertUser(club1, "coach", "coach1");
        UUID coach2 = insertUser(club1, "coach", "coach2");
        UUID coach3 = insertUser(club2, "coach", "coach3");

        UUID player = insertUser(club1, "player", "player");

        LocalDate date = LocalDate.now().plusDays(6);

        IndividualTrainingSlot bookedSlot =
                individualTrainingService.createSlot(
                        club1, coach1, date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        IndividualTrainingSlot availableSlot =
                individualTrainingService.createSlot(
                        club1, coach1, date,
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0)
                );

        IndividualTrainingSlot cancelledSlot =
                individualTrainingService.createSlot(
                        club1, coach1, date,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                );

        individualTrainingService.bookSlot(
                club1, bookedSlot.getId(), player
        );

        individualTrainingService.cancelSlot(
                club1, coach1, cancelledSlot.getId()
        );

        // Another coach in the same club.
        individualTrainingService.createSlot(
                club1, coach2, date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        individualTrainingService.createSlot(
                club2, coach3, date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        List<CoachScheduleResponse> result =
                coachScheduleService.getMySchedule(
                        club1, coach1
                );

        assertEquals(3, result.size());

        CoachScheduleResponse booked = result.stream()
                .filter(r -> r.slotId().equals(bookedSlot.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                booked.slotStatus()
        );

        assertEquals(player, booked.playerId());
        assertNotNull(booked.reservationId());
        assertNotNull(booked.playerFirstName());
        assertNotNull(booked.playerLastName());

        CoachScheduleResponse available = result.stream()
                .filter(r -> r.slotId().equals(availableSlot.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                available.slotStatus()
        );

        assertNull(available.playerId());
        assertNull(available.reservationId());

        CoachScheduleResponse cancelled = result.stream()
                .filter(r -> r.slotId().equals(cancelledSlot.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                cancelled.slotStatus()
        );

        assertNull(cancelled.playerId());
    }

    @Test
    void shouldReturnEmptyListsWhenNoReservationsOrSlotsExist() {

        UUID clubId = insertClub("Empty Schedule Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        assertTrue(
                reservationService.getMyReservations(
                        clubId, playerId
                ).isEmpty()
        );

        assertTrue(
                coachScheduleService.getMySchedule(
                        clubId, coachId
                ).isEmpty()
        );
    }
}

