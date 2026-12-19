
package com.tennisclub.tennis_club_manager.training.group;

import java.util.Map;
import java.util.UUID;

public record GroupEnrollmentResponse(
        UUID id,
        UUID groupTrainingId,
        UUID playerId,
        GroupEnrollment.EnrollmentStatus status,
        Integer queuePosition,
        String playerName
) {

    public static GroupEnrollmentResponse from(
            GroupEnrollment enrollment
    ) {
        return from(enrollment, Map.of());
    }

    public static GroupEnrollmentResponse from(
            GroupEnrollment enrollment,
            Map<UUID, String> names
    ) {
        return new GroupEnrollmentResponse(
                enrollment.getId(),
                enrollment.getGroupTrainingId(),
                enrollment.getPlayerId(),
                enrollment.getStatus(),
                enrollment.getQueuePosition(),
                enrollment.getPlayerId() != null ? names.get(enrollment.getPlayerId()) : null
        );
    }
}
