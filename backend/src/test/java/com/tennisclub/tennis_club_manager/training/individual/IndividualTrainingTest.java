package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IndividualTrainingTest {

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final LocalDate date = LocalDate.now().plusDays(10);

    private IndividualTraining createSlot() {
        return new IndividualTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    @Test
    void shouldCreateAvailableSlotWithoutPlayer() {

        IndividualTraining training = createSlot();

        assertEquals(
                IndividualTraining.TrainingStatus.available,
                training.getStatus()
        );
        assertNull(training.getPlayerId());
        assertEquals(clubId, training.getClubId());
        assertEquals(coachId, training.getCoachId());
        assertEquals(date, training.getScheduledDate());
        assertEquals(LocalTime.of(10, 0), training.getStartTime());
        assertEquals(LocalTime.of(11, 0), training.getEndTime());
        assertNotNull(training.getCreatedAt());
    }

    @Test
    void shouldRejectEndBeforeOrEqualToStart() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new IndividualTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(11, 0),
                        LocalTime.of(10, 0)
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new IndividualTraining(
                        clubId,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(10, 0)
                )
        );
    }

    @Test
    void shouldRejectMissingRequiredFields() {

        assertThrows(
                NullPointerException.class,
                () -> new IndividualTraining(
                        null,
                        coachId,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> new IndividualTraining(
                        clubId,
                        null,
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                )
        );
    }

    @Test
    void shouldBookAvailableSlotAndSetPlayer() {

        IndividualTraining training = createSlot();

        training.book(playerId);

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                training.getStatus()
        );
        assertEquals(playerId, training.getPlayerId());
    }

    @Test
    void shouldRejectBookingWithoutPlayer() {

        IndividualTraining training = createSlot();

        assertThrows(
                NullPointerException.class,
                () -> training.book(null)
        );

        assertEquals(
                IndividualTraining.TrainingStatus.available,
                training.getStatus()
        );
    }

    @Test
    void shouldRejectDoubleBooking() {

        IndividualTraining training = createSlot();

        training.book(playerId);

        assertThrows(
                IllegalStateException.class,
                () -> training.book(UUID.randomUUID())
        );

        assertEquals(playerId, training.getPlayerId());
    }

    @Test
    void shouldReleaseBookedSlotAndClearPlayer() {

        IndividualTraining training = createSlot();

        training.book(playerId);
        training.release();

        assertEquals(
                IndividualTraining.TrainingStatus.available,
                training.getStatus()
        );
        assertNull(training.getPlayerId());
    }

    @Test
    void shouldAllowRebookingAfterRelease() {

        IndividualTraining training = createSlot();
        UUID secondPlayer = UUID.randomUUID();

        training.book(playerId);
        training.release();
        training.book(secondPlayer);

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                training.getStatus()
        );
        assertEquals(secondPlayer, training.getPlayerId());
    }

    @Test
    void shouldRejectReleasingAvailableSlot() {

        IndividualTraining training = createSlot();

        assertThrows(
                IllegalStateException.class,
                training::release
        );
    }

    @Test
    void shouldCancelAvailableSlot() {

        IndividualTraining training = createSlot();

        training.cancel();

        assertEquals(
                IndividualTraining.TrainingStatus.cancelled,
                training.getStatus()
        );
        assertNull(training.getPlayerId());
    }

    @Test
    void shouldRejectBookingCancelledSlot() {

        IndividualTraining training = createSlot();

        training.cancel();

        assertThrows(
                IllegalStateException.class,
                () -> training.book(playerId)
        );
    }

    @Test
    void shouldRejectCancellingBookedSlot() {

        IndividualTraining training = createSlot();

        training.book(playerId);

        assertThrows(
                IllegalStateException.class,
                training::cancel
        );

        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                training.getStatus()
        );
    }

    @Test
    void shouldRescheduleAvailableSlot() {

        IndividualTraining training = createSlot();
        LocalDate newDate = date.plusDays(1);

        training.reschedule(
                newDate,
                LocalTime.of(14, 0),
                LocalTime.of(15, 30)
        );

        assertEquals(newDate, training.getScheduledDate());
        assertEquals(LocalTime.of(14, 0), training.getStartTime());
        assertEquals(LocalTime.of(15, 30), training.getEndTime());
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                training.getStatus()
        );
    }

    @Test
    void shouldRejectReschedulingBookedSlot() {

        IndividualTraining training = createSlot();

        training.book(playerId);

        assertThrows(
                IllegalStateException.class,
                () -> training.reschedule(
                        date,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                )
        );

        assertEquals(LocalTime.of(10, 0), training.getStartTime());
    }

    @Test
    void shouldRejectReschedulingToInvalidInterval() {

        IndividualTraining training = createSlot();

        assertThrows(
                IllegalArgumentException.class,
                () -> training.reschedule(
                        date,
                        LocalTime.of(15, 0),
                        LocalTime.of(14, 0)
                )
        );

        assertEquals(LocalTime.of(10, 0), training.getStartTime());
        assertEquals(LocalTime.of(11, 0), training.getEndTime());
    }
}
