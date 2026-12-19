package com.tennisclub.tennis_club_manager;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<UserResponseDto> updateUserRole(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateRoleDto dto,
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        User updatedUser = userService.updateUserRole(
                currentUser.getClubId(),
                id,
                dto.getRole()
        );

        return ResponseEntity.ok(UserResponseDto.from(updatedUser));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponseDto>> getClubUsers(
            @AuthenticationPrincipal CustomUserDetails currentUser) {

        List<UserResponseDto> users = userService.getUsersByClub(currentUser.getClubId())
                .stream()
                .map(UserResponseDto::from)
                .toList();

        return ResponseEntity.ok(users);
    }
}
