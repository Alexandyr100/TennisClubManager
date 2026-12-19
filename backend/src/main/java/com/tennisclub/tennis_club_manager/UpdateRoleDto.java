package com.tennisclub.tennis_club_manager;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateRoleDto {
    @NotNull(message = "Role is mandatory")
    private Role role;
}
