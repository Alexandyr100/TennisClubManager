
package com.tennisclub.tennis_club_manager.training.group;

import java.util.UUID;

public record GroupEnrollmentResponse(
        UUID id,
        UUID groupTrainingId,
        UUID playerId,
        GroupEnrollment.EnrollmentStatus status,
        Integer queuePosition
) {

    public static GroupEnrollmentResponse from(
            GroupEnrollment enrollment
    ) {
        return new GroupEnrollmentResponse(
                enrollment.getId(),
                enrollment.getGroupTrainingId(),
                enrollment.getPlayerId(),
                enrollment.getStatus(),
                enrollment.getQueuePosition()
        );
    }
}
