
package com.tennisclub.tennis_club_manager.training.group;

import java.util.List;
import java.util.UUID;

public record GroupTrainingParticipantsResponse(
        UUID trainingId,
        List<GroupEnrollmentResponse> mainPlayers,
        List<GroupEnrollmentResponse> reserves,
        int freeMainSlots,
        int freeReserveSlots
) {
}
