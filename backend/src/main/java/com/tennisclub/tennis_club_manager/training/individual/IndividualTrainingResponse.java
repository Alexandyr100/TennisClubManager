package com.tennisclub.tennis_club_manager.training.individual;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;

public record IndividualTrainingResponse(

        UUID id,
        UUID clubId,
        UUID coachId,
        UUID playerId,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        IndividualTraining.TrainingStatus status,
        LocalDateTime createdAt,
        String coachName,
        String playerName

) {

    public static IndividualTrainingResponse from(
            IndividualTraining training
    ) {
        return from(training, Map.of());
    }

    public static IndividualTrainingResponse from(
            IndividualTraining training,
            Map<UUID, String> names
    ) {
        return new IndividualTrainingResponse(
                training.getId(),
                training.getClubId(),
                training.getCoachId(),
                training.getPlayerId(),
                training.getScheduledDate(),
                training.getStartTime(),
                training.getEndTime(),
                training.getStatus(),
                training.getCreatedAt(),
                training.getCoachId() != null ? names.get(training.getCoachId()) : null,
                training.getPlayerId() != null ? names.get(training.getPlayerId()) : null
        );
    }
}
