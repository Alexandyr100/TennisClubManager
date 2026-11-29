package tennis_club_manager;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateRoleDto {
    @NotNull(message = "Role is mandatory")
    private Role newRole;
    private Boolean isApproved;
}
