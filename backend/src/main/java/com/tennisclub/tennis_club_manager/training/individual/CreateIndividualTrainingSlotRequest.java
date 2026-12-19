
package com.tennisclub.tennis_club_manager.training.individual;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record CreateIndividualTrainingSlotRequest(

        @NotNull
        LocalDate scheduledDate,

        @NotNull
        LocalTime startTime,

        @NotNull
        LocalTime endTime

) {
}
