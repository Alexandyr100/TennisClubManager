package tennis_club_manager.training.individual;

import tennis_club_manager.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public record CoachScheduleResponse(
        UUID slotId,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        IndividualTrainingSlot.SlotStatus slotStatus,
        UUID reservationId,
        UUID playerId,
        String playerFirstName,
        String playerLastName,
        IndividualTrainingReservation.ReservationStatus reservationStatus,
        LocalDateTime bookedAt
) {

    public static CoachScheduleResponse from(
            IndividualTrainingSlot slot,
            IndividualTrainingReservation reservation,
            User player
    ) {
        return new CoachScheduleResponse(
                slot.getId(),
                slot.getScheduledDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getStatus(),

                reservation != null ? reservation.getId() : null,
                player != null ? player.getId() : null,
                player != null ? player.getFirstName() : null,
                player != null ? player.getLastName() : null,

                reservation != null ? reservation.getStatus() : null,
                reservation != null ? reservation.getBookedAt() : null
        );
    }
}

