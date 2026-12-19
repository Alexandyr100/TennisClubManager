package tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IndividualTrainingSlotUpdateTest {

    private IndividualTrainingSlot createAvailableSlot() {
        return new IndividualTrainingSlot(
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    @Test
    void shouldUpdateAvailableSlotSuccessfully() {
        IndividualTrainingSlot slot = createAvailableSlot();

        LocalDate newDate = LocalDate.now().plusDays(5);

        slot.updateSchedule(
                newDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 0)
        );

        assertEquals(newDate, slot.getScheduledDate());
        assertEquals(LocalTime.of(14, 0), slot.getStartTime());
        assertEquals(LocalTime.of(15, 0), slot.getEndTime());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );
    }

    @Test
    void shouldRejectUpdatingBookedSlot() {
        IndividualTrainingSlot slot = createAvailableSlot();

        slot.book();

        assertThrows(
                IllegalStateException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().plusDays(5),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );
    }

    @Test
    void shouldRejectUpdatingCancelledSlot() {
        IndividualTrainingSlot slot = createAvailableSlot();

        slot.cancel();

        assertThrows(
                IllegalStateException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().plusDays(5),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );
    }

    @Test
    void shouldRejectEndTimeBeforeStartTime() {
        IndividualTrainingSlot slot = createAvailableSlot();

        assertThrows(
                IllegalArgumentException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().plusDays(5),
                        LocalTime.of(15, 0),
                        LocalTime.of(14, 0)
                )
        );
    }

    @Test
    void shouldRejectEqualStartAndEndTime() {
        IndividualTrainingSlot slot = createAvailableSlot();

        assertThrows(
                IllegalArgumentException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().plusDays(5),
                        LocalTime.of(14, 0),
                        LocalTime.of(14, 0)
                )
        );
    }

    @Test
    void shouldRejectUpdatingSlotToPastDate() {
        IndividualTrainingSlot slot = createAvailableSlot();

        assertThrows(
                IllegalStateException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().minusDays(1),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );
    }

    @Test
    void shouldRejectUpdatingAlreadyStartedSlot() {
        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.now().minusDays(2),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        assertThrows(
                IllegalStateException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().plusDays(5),
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );
    }

    @Test
    void shouldPreserveOriginalScheduleAfterFailedUpdate() {
        IndividualTrainingSlot slot = createAvailableSlot();

        LocalDate originalDate = slot.getScheduledDate();
        LocalTime originalStart = slot.getStartTime();
        LocalTime originalEnd = slot.getEndTime();

        assertThrows(
                IllegalArgumentException.class,
                () -> slot.updateSchedule(
                        LocalDate.now().plusDays(5),
                        LocalTime.of(16, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertEquals(originalDate, slot.getScheduledDate());
        assertEquals(originalStart, slot.getStartTime());
        assertEquals(originalEnd, slot.getEndTime());
    }
}

