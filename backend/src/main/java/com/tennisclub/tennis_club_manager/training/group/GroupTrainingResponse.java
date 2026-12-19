
package com.tennisclub.tennis_club_manager.training.group;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GroupTrainingResponse(

        UUID id,
        UUID clubId,
        UUID coachId,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        String level,
        GroupTraining.TrainingStatus status,
        String coachName,

        String coachFirstName,
        String coachLastName,
        Long mainPlayersCount,
        Long reservePlayersCount,
        GroupEnrollment.EnrollmentStatus myEnrollmentStatus,
        Integer myReservePosition

) {

    public GroupTrainingResponse(
            UUID id,
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            String level,
            GroupTraining.TrainingStatus status
    ) {
        this(
                id,
                clubId,
                coachId,
                scheduledDate,
                startTime,
                endTime,
                level,
                status,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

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
                training.getCoachId() != null ? names.get(training.getCoachId()) : null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    public static GroupTrainingResponse from(
            GroupTraining training,
            String coachFirstName,
            String coachLastName,
            long mainPlayersCount,
            long reservePlayersCount,
            GroupEnrollment.EnrollmentStatus myEnrollmentStatus,
            Integer myReservePosition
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
                coachFirstName + " " + coachLastName,
                coachFirstName,
                coachLastName,
                mainPlayersCount,
                reservePlayersCount,
                myEnrollmentStatus,
                myReservePosition
        );
    }
}
