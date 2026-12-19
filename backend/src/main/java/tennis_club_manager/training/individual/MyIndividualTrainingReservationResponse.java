package tennis_club_manager.training.individual;

import tennis_club_manager.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public record MyIndividualTrainingReservationResponse(
        UUID reservationId,
        UUID slotId,
        UUID coachId,
        String coachFirstName,
        String coachLastName,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        IndividualTrainingReservation.ReservationStatus status,
        LocalDateTime bookedAt,
        LocalDateTime cancelledAt
) {

    public static MyIndividualTrainingReservationResponse from(
            IndividualTrainingReservation reservation,
            IndividualTrainingSlot slot,
            User coach
    ) {
        return new MyIndividualTrainingReservationResponse(
                reservation.getId(),
                slot.getId(),
                coach.getId(),
                coach.getFirstName(),
                coach.getLastName(),
                slot.getScheduledDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                reservation.getStatus(),
                reservation.getBookedAt(),
                reservation.getCancelledAt()
        );
    }
}
