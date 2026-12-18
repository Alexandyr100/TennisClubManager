
package com.tennisclub.tennis_club_manager.training.group;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;

public record GroupTrainingResponse(

        UUID id,
        UUID clubId,
        UUID coachId,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        String level,
        GroupTraining.TrainingStatus status,
        String coachName

) {

    public static GroupTrainingResponse from(
            GroupTraining training
    ) {
        return from(training, Map.of());
    }

    public static GroupTrainingResponse from(
            GroupTraining training,
            Map<UUID, String> names
    ) {
        return new GroupTrainingResponse(
                training.getId(),
                training.getClubId(),
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                training.getLevel(),
                training.getStatus(),
                training.getCoachId() != null ? names.get(training.getCoachId()) : null
        );
    }
}
