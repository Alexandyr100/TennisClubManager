package tennis_club_manager;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tennis_club_manager.training.TrainingPrincipal;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/coaches")
public class CoachController {

    private final UserRepo userRepo;

    public CoachController(UserRepo userRepo) {
        this.userRepo = userRepo;
    }

    @GetMapping
    public ResponseEntity<List<CoachResponse>> getCoaches(
            Authentication authentication
    ) {
        UUID clubId = requireAuthenticatedClubId(authentication);

        List<CoachResponse> coaches = userRepo
                .findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
                        clubId,
                        Role.coach
                )
                .stream()
                .map(CoachResponse::from)
                .toList();

        return ResponseEntity.ok(coaches);
    }

    private UUID requireAuthenticatedClubId(
            Authentication authentication
    ) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        boolean hasAllowedRole = authentication.getAuthorities()
                .stream()
                .anyMatch(authority -> {
                    String role = authority.getAuthority();

                    return "ROLE_PLAYER".equals(role)
                            || "ROLE_COACH".equals(role)
                            || "ROLE_ADMIN".equals(role);
                });

        if (!hasAllowedRole) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Access denied"
            );
        }

        if (!(authentication.getPrincipal()
                instanceof TrainingPrincipal principal)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid authentication principal"
            );
        }

        UUID clubId = principal.getClubId();

        if (clubId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Club context required"
            );
        }

        return clubId;
    }
}
