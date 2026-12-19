package tennis_club_manager.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import tennis_club_manager.training.group.GroupTraining;
import tennis_club_manager.training.group.GroupTrainingRepository;
import tennis_club_manager.training.individual.IndividualTrainingNotFoundException;
import tennis_club_manager.training.individual.IndividualTrainingService;
import tennis_club_manager.training.individual.IndividualTrainingSlot;
import tennis_club_manager.training.individual.IndividualTrainingSlotRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IndividualTrainingSlotUpdateIntegrationTest
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private IndividualTrainingService trainingService;

    @Autowired
    private IndividualTrainingSlotRepository slotRepository;

    @Autowired
    private GroupTrainingRepository groupTrainingRepository;

    private final LocalDate futureDate =
            LocalDate.now().plusDays(30);

    private IndividualTrainingSlot createSlot(
            UUID clubId,
            UUID coachId,
            LocalDate date,
            int startHour,
            int endHour
    ) {
        return trainingService.createSlot(
                clubId,
                coachId,
                date,
                LocalTime.of(startHour, 0),
                LocalTime.of(endHour, 0)
        );
    }

    @Test
    void shouldPersistUpdatedScheduleInPostgres() {

        UUID clubId = insertClub("Update Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        UUID originalId = slot.getId();
        LocalDate newDate = futureDate.plusDays(2);

        trainingService.updateSlot(
                clubId,
                coachId,
                originalId,
                newDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0)
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(originalId).orElseThrow();

        assertEquals(originalId, reloaded.getId());
        assertEquals(clubId, reloaded.getClubId());
        assertEquals(coachId, reloaded.getCoachId());
        assertEquals(newDate, reloaded.getScheduledDate());
        assertEquals(LocalTime.of(14, 0), reloaded.getStartTime());
        assertEquals(LocalTime.of(15, 0), reloaded.getEndTime());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                reloaded.getStatus()
        );
    }

    @Test
    void shouldAllowUpdatingSlotWithoutConflictingWithItself() {

        UUID clubId = insertClub("Self Overlap Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        trainingService.updateSlot(
                clubId,
                coachId,
                slot.getId(),
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(12, 0)
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(LocalTime.of(10, 0), reloaded.getStartTime());
        assertEquals(LocalTime.of(12, 0), reloaded.getEndTime());
    }

    @Test
    void shouldRejectOverlappingIndividualTraining() {

        UUID clubId = insertClub("Individual Overlap Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        createSlot(clubId, coachId, futureDate, 14, 15);

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.updateSlot(
                        clubId,
                        coachId,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(14, 30),
                        LocalTime.of(15, 30)
                )
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(LocalTime.of(10, 0), reloaded.getStartTime());
        assertEquals(LocalTime.of(11, 0), reloaded.getEndTime());
    }

    @Test
    void shouldRejectOverlappingGroupTraining() {

        UUID clubId = insertClub("Group Overlap Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        groupTrainingRepository.saveAndFlush(
                new GroupTraining(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0),
                        "Intermediate"
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.updateSlot(
                        clubId,
                        coachId,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(14, 30),
                        LocalTime.of(15, 30)
                )
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(LocalTime.of(10, 0), reloaded.getStartTime());
        assertEquals(LocalTime.of(11, 0), reloaded.getEndTime());
    }

    @Test
    void shouldRejectUpdatingBookedSlot() {

        UUID clubId = insertClub("Booked Slot Club");
        UUID coachId = insertUser(clubId, "coach", "coach");
        UUID playerId = insertUser(clubId, "player", "player");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        trainingService.bookSlot(
                clubId,
                slot.getId(),
                playerId
        );

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.updateSlot(
                        clubId,
                        coachId,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                reloaded.getStatus()
        );

        assertEquals(LocalTime.of(10, 0), reloaded.getStartTime());
    }

    @Test
    void shouldRejectUpdatingCancelledSlot() {

        UUID clubId = insertClub("Cancelled Slot Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        trainingService.cancelSlot(
                clubId,
                coachId,
                slot.getId()
        );

        assertThrows(
                IllegalStateException.class,
                () -> trainingService.updateSlot(
                        clubId,
                        coachId,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                reloaded.getStatus()
        );
    }

    @Test
    void shouldRejectDifferentCoachAndDifferentClub() {

        UUID club1 = insertClub("Owner Club 1");
        UUID club2 = insertClub("Owner Club 2");

        UUID coach1 = insertUser(club1, "coach", "coach1");
        UUID coach2 = insertUser(club1, "coach", "coach2");

        IndividualTrainingSlot slot =
                createSlot(club1, coach1, futureDate, 10, 11);

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> trainingService.updateSlot(
                        club1,
                        coach2,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertThrows(
                IndividualTrainingNotFoundException.class,
                () -> trainingService.updateSlot(
                        club2,
                        coach1,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(LocalTime.of(10, 0), reloaded.getStartTime());
        assertEquals(LocalTime.of(11, 0), reloaded.getEndTime());
    }

    @Test
    void shouldNotPersistInvalidSchedule() {

        UUID clubId = insertClub("Invalid Schedule Club");
        UUID coachId = insertUser(clubId, "coach", "coach");

        IndividualTrainingSlot slot =
                createSlot(clubId, coachId, futureDate, 10, 11);

        assertThrows(
                IllegalArgumentException.class,
                () -> trainingService.updateSlot(
                        clubId,
                        coachId,
                        slot.getId(),
                        futureDate,
                        LocalTime.of(16, 0),
                        LocalTime.of(15, 0)
                )
        );

        IndividualTrainingSlot reloaded =
                slotRepository.findById(slot.getId()).orElseThrow();

        assertEquals(futureDate, reloaded.getScheduledDate());
        assertEquals(LocalTime.of(10, 0), reloaded.getStartTime());
        assertEquals(LocalTime.of(11, 0), reloaded.getEndTime());
    }
}

