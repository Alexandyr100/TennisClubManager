
package com.tennisclub.tennis_club_manager.training.individual;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record IndividualTrainingSlotResponse(

        UUID id,
        UUID clubId,
        UUID coachId,
        LocalDate scheduledDate,
        LocalTime startTime,
        LocalTime endTime,
        IndividualTrainingSlot.SlotStatus status

) {

    public static IndividualTrainingSlotResponse from(
            IndividualTrainingSlot slot
    ) {
        return new IndividualTrainingSlotResponse(
                slot.getId(),
                slot.getClubId(),
                slot.getCoachId(),
                slot.getScheduledDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getStatus()
        );
    }
}
