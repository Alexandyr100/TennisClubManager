package tennis_club_manager.training.individual;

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

@RestController
@RequestMapping("/api/individual-training-slots")
public class CoachScheduleController {

    private final CoachScheduleService coachScheduleService;

    public CoachScheduleController(
            CoachScheduleService coachScheduleService
    ) {
        this.coachScheduleService = coachScheduleService;
    }

    @GetMapping("/my-schedule")
    public ResponseEntity<List<CoachScheduleResponse>>
    getMySchedule(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        boolean isCoach = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_COACH".equals(authority.getAuthority())
                );

        if (!isCoach) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only coaches can view their schedules"
            );
        }

        if (!(authentication.getPrincipal()
                instanceof TrainingPrincipal principal)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid authentication principal"
            );
        }

        if (principal.getUserId() == null
                || principal.getClubId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User or club context is missing"
            );
        }

        List<CoachScheduleResponse> schedule =
                coachScheduleService.getMySchedule(
                        principal.getClubId(),
                        principal.getUserId()
                );

        return ResponseEntity.ok(schedule);
    }
}
