package com.tennisclub.tennis_club_manager;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.UUID;

@Data
public class UserRegistrationDto {
    @NotBlank(message = "First name is mandatory")
    private String firstName;

    @NotBlank(message = "Last name is mandatory")
    private String lastName;

    @Email(message = "Invalid email format")
    @NotBlank(message = "Email is mandatory")
    private String email;

    @NotBlank(message = "Password is mandatory")
    @Size(min = 8)
    private String password;

    @NotNull(message = "Tennis club ID is mandatory")
    private UUID clubId;

    @NotNull(message = "Privacy policy consent is mandatory")
    @AssertTrue(message = "You must accept the privacy policy")
    private Boolean privacyPolicyAccepted;
}
