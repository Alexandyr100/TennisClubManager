package tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import tennis_club_manager.training.individual.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CoachCancellationIntegrationTest
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private IndividualTrainingService trainingService;

    @Autowired
    private IndividualTrainingSlotRepository slotRepository;

    @Autowired
    private IndividualTrainingReservationRepository reservationRepository;

    private final LocalDate futureDate =
            LocalDate.now().plusDays(20);

    private IndividualTrainingSlot createSlot(
            UUID clubId,
            UUID coachId
    ) {
        return trainingService.createSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    @Test
    void shouldPersistCoachCancellationAndPreserveReservationHistory() {

        UUID clubId = insertClub("Coach Cancellation Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        IndividualTrainingSlot slot = createSlot(clubId, coachId);

        IndividualTrainingReservation reservation =
                trainingService.bookSlot(
                        clubId,
                        slot.getId(),
                        playerId
                );

        UUID reservationId = reservation.getId();
        LocalDateTime originalBookedAt =
                reservationRepository.findById(reservationId)
                        .orElseThrow()
                        .getBookedAt();


        IndividualTrainingSlot result =
                trainingService.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slot.getId()
                );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                result.getStatus()
        );

        IndividualTrainingSlot savedSlot =
                slotRepository.findById(slot.getId()).orElseThrow();

        IndividualTrainingReservation savedReservation =
                reservationRepository.findById(reservationId)
                        .orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                savedSlot.getStatus()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                savedReservation.getStatus()
        );

        assertEquals(playerId, savedReservation.getPlayerId());
        assertEquals(slot.getId(), savedReservation.getSlotId());

        assertEquals(
                originalBookedAt,
                savedReservation.getBookedAt()
        );

        assertNotNull(savedReservation.getCancelledAt());

        assertTrue(
                reservationRepository.findBySlotIdAndStatus(
                        slot.getId(),
                        IndividualTrainingReservation.ReservationStatus.booked
                ).isEmpty()
        );
    }

    @Test
    void shouldPreventBookingCancelledTrainingAgain() {

        UUID clubId = insertClub("Rebooking Protection Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        UUID player1 = insertUser(clubId, "player", "player1");
        UUID player2 = insertUser(clubId, "player", "player2");

        IndividualTrainingSlot slot = createSlot(clubId, coachId);

        trainingService.bookSlot(
                clubId,
                slot.getId(),
                player1
        );

        trainingService.cancelBookedSlotByCoach(
                clubId,
                coachId,
                slot.getId()
        );

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.bookSlot(
                        clubId,
                        slot.getId(),
                        player2
                )
        );

        assertTrue(
                reservationRepository.findBySlotIdAndStatus(
                        slot.getId(),
                        IndividualTrainingReservation.ReservationStatus.booked
                ).isEmpty()
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                slotRepository.findById(slot.getId())
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldRejectCancellationOfAvailableSlot() {

        UUID clubId = insertClub("Available Slot Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot = createSlot(clubId, coachId);

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slot.getId()
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slotRepository.findById(slot.getId())
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldRejectAlreadyCancelledSlot() {

        UUID clubId = insertClub("Already Cancelled Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        IndividualTrainingSlot slot = createSlot(clubId, coachId);

        trainingService.bookSlot(
                clubId,
                slot.getId(),
                playerId
        );

        trainingService.cancelBookedSlotByCoach(
                clubId,
                coachId,
                slot.getId()
        );

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slot.getId()
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                slotRepository.findById(slot.getId())
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldRejectCancellationByAnotherCoachOrClub() {

        UUID club1 = insertClub("Cancellation Club 1");
        UUID club2 = insertClub("Cancellation Club 2");

        UUID ownerCoach = insertUser(club1, "coach", "owner");
        UUID otherCoach = insertUser(club1, "coach", "other");
        UUID externalCoach = insertUser(club2, "coach", "external");

        UUID playerId = insertUser(club1, "player", "player");

        IndividualTrainingSlot slot =
                createSlot(club1, ownerCoach);

        IndividualTrainingReservation reservation =
                trainingService.bookSlot(
                        club1,
                        slot.getId(),
                        playerId
                );

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> trainingService.cancelBookedSlotByCoach(
                        club1,
                        otherCoach,
                        slot.getId()
                )
        );

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> trainingService.cancelBookedSlotByCoach(
                        club2,
                        externalCoach,
                        slot.getId()
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slotRepository.findById(slot.getId())
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                reservationRepository.findById(reservation.getId())
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldRejectCancellationOfPastTraining() {

        UUID clubId = insertClub("Past Training Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        IndividualTrainingSlot pastSlot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        LocalDate.now().minusDays(2),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        pastSlot.book();

        pastSlot = slotRepository.saveAndFlush(pastSlot);

        IndividualTrainingReservation reservation =
                reservationRepository.saveAndFlush(
                        new IndividualTrainingReservation(
                                pastSlot.getId(),
                                playerId
                        )
                );

        UUID slotId = pastSlot.getId();

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.cancelBookedSlotByCoach(
                        clubId,
                        coachId,
                        slotId
                )
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slotRepository.findById(slotId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                reservationRepository.findById(reservation.getId())
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldPreserveExistingPlayerCancellationBehavior() {

        UUID clubId = insertClub("Player Cancellation Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        IndividualTrainingSlot slot = createSlot(clubId, coachId);

        IndividualTrainingReservation reservation =
                trainingService.bookSlot(
                        clubId,
                        slot.getId(),
                        playerId
                );

        trainingService.cancelReservation(
                clubId,
                slot.getId(),
                playerId
        );

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slotRepository.findById(slot.getId())
                        .orElseThrow()
                        .getStatus()
        );

        IndividualTrainingReservation savedReservation =
                reservationRepository.findById(reservation.getId())
                        .orElseThrow();

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                savedReservation.getStatus()
        );

        assertNotNull(savedReservation.getCancelledAt());
    }
}
