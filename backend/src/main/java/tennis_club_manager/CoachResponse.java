package tennis_club_manager;

import java.util.UUID;

public record CoachResponse(
        UUID id,
        String firstName,
        String lastName
) {
    public static CoachResponse from(User coach) {
        return new CoachResponse(
                coach.getId(),
                coach.getFirstName(),
                coach.getLastName()
        );
    }
}

