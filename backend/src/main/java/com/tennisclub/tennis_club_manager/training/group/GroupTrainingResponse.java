
package com.tennisclub.tennis_club_manager.training.group;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record GroupTrainingResponse(

        UUID id,
        UUID clubId,
        UUID coachId,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        String level,
        GroupTraining.TrainingStatus status

) {

    public static GroupTrainingResponse from(
            GroupTraining training
    ) {
        return new GroupTrainingResponse(
                training.getId(),
                training.getClubId(),
                training.getCoachId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                training.getLevel(),
                training.getStatus()
        );
    }
}
