package tennis_club_manager;

import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(("/api/admin"))
@RequiredArgsConstructor
public class AdminController {
    private final UserRepo userRepo;
    private final UserService userService;

    public void updateUserRole(UUID adminId, UUID targetUserId, Role newRole, Boolean isApproved) {

        User admin = userRepo.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin not found with ID: " + adminId));
        User targetUser = userRepo.findById(targetUserId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + adminId));

        UUID adminClubId = admin.getClub().getId();
        UUID targetClubId = targetUser.getClub().getId();

        if(!adminClubId.equals(targetClubId))
            throw new AccessDeniedException("Admins can only change roles within their club");
        targetUser.setRole(newRole);

        if(isApproved != null)
            targetUser.setIsApproved(isApproved);

        userRepo.save(targetUser);
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponseDto>> getClubUsers(@AuthenticationPrincipal CustomUserDetails currentUser) {
        List<UserResponseDto> users = userService.getUsersByClub(currentUser.getClubId())
                .stream()
                .map(UserResponseDto::from)
                .toList();

        return ResponseEntity.ok(users);
    }

}
