
package com.tennisclub.tennis_club_manager.training.individual;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "individual_training_reservations")
public class IndividualTrainingReservation {

    public enum ReservationStatus {
        booked,
        cancelled
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "slot_id", nullable = false)
    private UUID slotId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status;

    @Column(
            name = "booked_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime bookedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    protected IndividualTrainingReservation() {
        // Required by JPA
    }

    public IndividualTrainingReservation(
            UUID slotId,
            UUID playerId
    ) {
        this.slotId = Objects.requireNonNull(slotId);
        this.playerId = Objects.requireNonNull(playerId);

        this.status = ReservationStatus.booked;
        this.bookedAt = LocalDateTime.now();
    }

    // Cancel an active reservation
    public void cancel() {

        if (status != ReservationStatus.booked) {
            throw new IllegalStateException(
                    "Reservation is already cancelled"
            );
        }

        this.status = ReservationStatus.cancelled;
        this.cancelledAt = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getSlotId() {
        return slotId;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public LocalDateTime getBookedAt() {
        return bookedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }
}
