package com.tennisclub.tennis_club_manager.training.individual;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "individual_trainings")
public class IndividualTraining {

    public enum TrainingStatus {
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

    @Column(name = "player_id")
    private UUID playerId;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(
            name = "status",
            nullable = false,
            columnDefinition = "individual_training_status"
    )
    private TrainingStatus status;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    protected IndividualTraining() {
    }

    public IndividualTraining(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        this.clubId = Objects.requireNonNull(clubId);
        this.coachId = Objects.requireNonNull(coachId);
        this.scheduledDate = Objects.requireNonNull(scheduledDate);
        this.startTime = Objects.requireNonNull(startTime);
        this.endTime = Objects.requireNonNull(endTime);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        this.status = TrainingStatus.available;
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

    public UUID getPlayerId() {
        return playerId;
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

    public TrainingStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void book(UUID playerId) {

        Objects.requireNonNull(playerId);

        if (status != TrainingStatus.available) {
            throw new IllegalStateException(
                    "Training slot is not available"
            );
        }

        this.playerId = playerId;
        this.status = TrainingStatus.booked;
    }

    public void release() {

        if (status != TrainingStatus.booked) {
            throw new IllegalStateException(
                    "Training slot is not booked"
            );
        }

        this.playerId = null;
        this.status = TrainingStatus.available;
    }

    public void cancel() {

        if (status != TrainingStatus.available) {
            throw new IllegalStateException(
                    "Only available training slots can be cancelled"
            );
        }

        this.status = TrainingStatus.cancelled;
    }

    public void reschedule(
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        if (status != TrainingStatus.available) {
            throw new IllegalStateException(
                    "Only available training slots can be edited"
            );
        }

        this.scheduledDate = scheduledDate;
        this.startTime = startTime;
        this.endTime = endTime;
    }
}
