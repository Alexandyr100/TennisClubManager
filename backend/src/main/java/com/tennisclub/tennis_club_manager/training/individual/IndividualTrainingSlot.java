
package com.tennisclub.tennis_club_manager.training.individual;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "individual_training_slots")
public class IndividualTrainingSlot {

    public enum SlotStatus {
        available,
        booked,
        cancelled
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "club_id", nullable = false)
    private UUID clubId;

    @Column(name = "coach_id", nullable = false)
    private UUID coachId;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SlotStatus status;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    protected IndividualTrainingSlot() {
    }

    public IndividualTrainingSlot(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        this.clubId = Objects.requireNonNull(clubId);
        this.coachId = Objects.requireNonNull(coachId);
        this.scheduledDate =
                Objects.requireNonNull(scheduledDate);
        this.startTime =
                Objects.requireNonNull(startTime);
        this.endTime =
                Objects.requireNonNull(endTime);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        this.status = SlotStatus.available;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getClubId() {
        return clubId;
    }

    public UUID getCoachId() {
        return coachId;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public SlotStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void book() {

        if (status != SlotStatus.available) {
            throw new IllegalStateException(
                    "Training slot is not available"
            );
        }

        this.status = SlotStatus.booked;
    }

    public void release() {

        if (status != SlotStatus.booked) {
            throw new IllegalStateException(
                    "Only booked slots can be released"
            );
        }

        this.status = SlotStatus.available;
    }

    public void cancel() {

        if (status != SlotStatus.available) {
            throw new IllegalStateException(
                    "Only available slots can be cancelled"
            );
        }

        this.status = SlotStatus.cancelled;
    }

}

