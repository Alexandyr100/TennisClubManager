
package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IndividualTrainingSlotTest {

    private IndividualTrainingSlot createSlot() {
        return new IndividualTrainingSlot(
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.now().plusDays(10),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    @Test
    void shouldCreateAvailableSlot() {

        IndividualTrainingSlot slot = createSlot();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );
    }

    @Test
    void shouldBookAvailableSlot() {

        IndividualTrainingSlot slot = createSlot();

        slot.book();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                slot.getStatus()
        );
    }

    @Test
    void shouldRejectDoubleBooking() {

        IndividualTrainingSlot slot = createSlot();

        slot.book();

        assertThrows(
                IllegalStateException.class,
                slot::book
        );
    }

    @Test
    void shouldReleaseBookedSlot() {

        IndividualTrainingSlot slot = createSlot();

        slot.book();
        slot.release();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                slot.getStatus()
        );
    }

    @Test
    void shouldRejectReleasingAvailableSlot() {

        IndividualTrainingSlot slot = createSlot();

        assertThrows(
                IllegalStateException.class,
                slot::release
        );
    }

    @Test
    void shouldCancelAvailableSlot() {

        IndividualTrainingSlot slot = createSlot();

        slot.cancel();

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                slot.getStatus()
        );
    }

    @Test
    void shouldRejectBookingCancelledSlot() {

        IndividualTrainingSlot slot = createSlot();

        slot.cancel();

        assertThrows(
                IllegalStateException.class,
                slot::book
        );
    }

    @Test
    void shouldRejectCancellingBookedSlot() {

        IndividualTrainingSlot slot = createSlot();

        slot.book();

        assertThrows(
                IllegalStateException.class,
                slot::cancel
        );
    }
}
