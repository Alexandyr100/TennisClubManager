package tennis_club_manager;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

@Getter
@AllArgsConstructor
public class UserResponseDto {

    private UUID id;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;
    private UUID clubId;
    private Integer eloRating;
    private Boolean isApproved;

    public static UserResponseDto from(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole(),
                user.getClub().getId(),
                user.getEloRating(),
                user.getIsApproved()
        );
    }
}
