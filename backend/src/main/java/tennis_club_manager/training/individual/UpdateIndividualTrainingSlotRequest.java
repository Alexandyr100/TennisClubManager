package tennis_club_manager.training.individual;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record UpdateIndividualTrainingSlotRequest(

        @NotNull(message = "Scheduled date is required")
        LocalDate scheduledDate,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime

){
}

