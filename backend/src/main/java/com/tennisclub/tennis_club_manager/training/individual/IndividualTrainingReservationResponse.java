
package com.tennisclub.tennis_club_manager.training.individual;

import java.time.LocalDateTime;
import java.util.UUID;

public record IndividualTrainingReservationResponse(

        UUID id,
        UUID slotId,
        UUID playerId,
        IndividualTrainingReservation.ReservationStatus status,
        LocalDateTime bookedAt,
        LocalDateTime cancelledAt

) {

    public static IndividualTrainingReservationResponse from(
            IndividualTrainingReservation reservation
    ) {
        return new IndividualTrainingReservationResponse(
                reservation.getId(),
                reservation.getSlotId(),
                reservation.getPlayerId(),
                reservation.getStatus(),
                reservation.getBookedAt(),
                reservation.getCancelledAt()
        );
    }
}
