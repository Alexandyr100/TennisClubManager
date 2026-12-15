package tennis_club_manager;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

        userService.updateUserRole(
                currentUser.getUserId(),
                id,
                dto.getNewRole(),
                dto.getIsApproved()
        );

        User updatedUser = userService.getUserById(id);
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
