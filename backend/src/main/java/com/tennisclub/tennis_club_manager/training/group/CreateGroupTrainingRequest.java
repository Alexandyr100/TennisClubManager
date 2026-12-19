
package com.tennisclub.tennis_club_manager.training.group;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record CreateGroupTrainingRequest(

        @NotNull
        UUID coachId,

        @NotNull
        LocalDate scheduledDate,

        @NotNull
        LocalTime startTime,

        @NotNull
        LocalTime endTime,

        @NotBlank
        String level

) {
}

