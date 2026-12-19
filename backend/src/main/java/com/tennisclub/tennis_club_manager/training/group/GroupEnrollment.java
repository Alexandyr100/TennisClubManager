
package com.tennisclub.tennis_club_manager.training.group;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "group_enrollments")
public class GroupEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "group_training_id", nullable = false)
    private UUID groupTrainingId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(
            name = "status",
            nullable = false,
            columnDefinition = "enrollment_status"
    )
    private EnrollmentStatus status;

    @Column(name = "queue_position")
    private Integer queuePosition;

    @Column(
            name = "enrolled_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime enrolledAt;

    public enum EnrollmentStatus {
        main,
        reserve,
        cancelled
    }

    protected GroupEnrollment() {
        // Required by JPA
    }

    public GroupEnrollment(
            UUID groupTrainingId,
            UUID playerId,
            EnrollmentStatus status,
            Integer queuePosition
    ) {
        this.groupTrainingId =
                Objects.requireNonNull(groupTrainingId);
        this.playerId =
                Objects.requireNonNull(playerId);
        this.status =
                Objects.requireNonNull(status);

        if (status == EnrollmentStatus.reserve) {
            if (queuePosition == null
                    || queuePosition < 1
                    || queuePosition > 4) {
                throw new IllegalArgumentException(
                        "Reserve position must be between 1 and 4"
                );
            }
        } else if (queuePosition != null) {
            throw new IllegalArgumentException(
                    "Only reserve players have a queue position"
            );
        }

        this.queuePosition = queuePosition;
    }

    @PrePersist
    protected void onCreate() {
        if (enrolledAt == null) {
            enrolledAt = LocalDateTime.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getGroupTrainingId() {
        return groupTrainingId;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    public Integer getQueuePosition() {
        return queuePosition;
    }

    public LocalDateTime getEnrolledAt() {
        return enrolledAt;
    }


    // Cancel an active enrollment
    public void cancel() {
        if (status == EnrollmentStatus.cancelled) {
            throw new IllegalStateException(
                    "Enrollment is already cancelled"
            );
        }

        this.status = EnrollmentStatus.cancelled;
        this.queuePosition = null;
    }

    // Promote the first reserve to a main player
    public void promoteToMain() {
        if (status != EnrollmentStatus.reserve) {
            throw new IllegalStateException(
                    "Only reserve players can be promoted"
            );
        }

        this.status = EnrollmentStatus.main;
        this.queuePosition = null;
    }

    // Update position after a reserve leaves
    public void updateReservePosition(int newPosition) {
        if (status != EnrollmentStatus.reserve) {
            throw new IllegalStateException(
                    "Only reserves have a queue position"
            );
        }

        if (newPosition < 1 || newPosition > 4) {
            throw new IllegalArgumentException(
                    "Reserve position must be between 1 and 4"
            );
        }

        this.queuePosition = newPosition;
    }

}