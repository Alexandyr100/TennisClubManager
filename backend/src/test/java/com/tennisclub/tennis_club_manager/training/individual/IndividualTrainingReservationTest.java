
package com.tennisclub.tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IndividualTrainingReservationTest {

    private IndividualTrainingReservation createReservation() {
        return new IndividualTrainingReservation(
                UUID.randomUUID(),
                UUID.randomUUID()
        );
    }

    @Test
    void shouldCreateBookedReservation() {

        IndividualTrainingReservation reservation =
                createReservation();

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                reservation.getStatus()
        );
    }

    @Test
    void shouldStoreSlotAndPlayerIds() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        playerId
                );

        assertEquals(slotId, reservation.getSlotId());
        assertEquals(playerId, reservation.getPlayerId());
    }

    @Test
    void shouldSetBookingTimestamp() {

        IndividualTrainingReservation reservation =
                createReservation();

        assertNotNull(reservation.getBookedAt());
        assertNull(reservation.getCancelledAt());
    }

    @Test
    void shouldCancelBookedReservation() {

        IndividualTrainingReservation reservation =
                createReservation();

        reservation.cancel();

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                reservation.getStatus()
        );

        assertNotNull(reservation.getCancelledAt());
    }

    @Test
    void shouldRejectDoubleCancellation() {

        IndividualTrainingReservation reservation =
                createReservation();

        reservation.cancel();

        assertThrows(
                IllegalStateException.class,
                reservation::cancel
        );
    }

    @Test
    void shouldRejectReservationWithoutPlayer() {

        UUID slotId = UUID.randomUUID();

        assertThrows(
                NullPointerException.class,
                () -> new IndividualTrainingReservation(
                        slotId,
                        null
                )
        );
    }

    @Test
    void shouldRejectReservationWithoutSlot() {

        UUID playerId = UUID.randomUUID();

        assertThrows(
                NullPointerException.class,
                () -> new IndividualTrainingReservation(
                        null,
                        playerId
                )
        );
    }
}

