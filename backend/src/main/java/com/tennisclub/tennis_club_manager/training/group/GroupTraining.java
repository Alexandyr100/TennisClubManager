
package com.tennisclub.tennis_club_manager.training.group;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "group_trainings")
public class GroupTraining {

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

    @Column(name = "level", nullable = false)
    private String level;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(
            name = "status",
            nullable = false,
            columnDefinition = "group_training_status"
    )
    private TrainingStatus status = TrainingStatus.scheduled;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    public enum TrainingStatus {
        scheduled,
        cancelled
    }

    protected GroupTraining() {
        // Required by JPA
    }

    public GroupTraining(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            String level
    ) {
        this.clubId = Objects.requireNonNull(clubId);
        this.coachId = Objects.requireNonNull(coachId);
        this.scheduledDate = Objects.requireNonNull(scheduledDate);
        this.startTime = Objects.requireNonNull(startTime);
        this.endTime = Objects.requireNonNull(endTime);
        this.level = Objects.requireNonNull(level);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        this.status = TrainingStatus.scheduled;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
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

    public String getLevel() {
        return level;
    }

    public TrainingStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void cancel() {

        if (status == TrainingStatus.cancelled) {
            throw new IllegalStateException(
                    "Training is already cancelled"
            );
        }

        this.status = TrainingStatus.cancelled;
    }

    public void updateDetails(
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            String level
    ) {

        if (status != TrainingStatus.scheduled) {
            throw new IllegalStateException(
                    "Cancelled training cannot be edited"
            );
        }

        Objects.requireNonNull(coachId);
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);
        Objects.requireNonNull(level);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        if (level.isBlank()) {
            throw new IllegalArgumentException(
                    "Training level cannot be blank"
            );
        }

        this.coachId = coachId;
        this.scheduledDate = scheduledDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.level = level;
    }
}