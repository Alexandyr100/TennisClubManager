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
public class MyIndividualTrainingReservationController {

    private final MyIndividualTrainingReservationService reservationService;

    public MyIndividualTrainingReservationController(
            MyIndividualTrainingReservationService reservationService
    ) {
        this.reservationService = reservationService;
    }

    @GetMapping("/my-reservations")
    public ResponseEntity<List<MyIndividualTrainingReservationResponse>>
    getMyReservations(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        boolean isPlayer = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_PLAYER".equals(authority.getAuthority())
                );

        if (!isPlayer) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only players can view their reservations"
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

        List<MyIndividualTrainingReservationResponse> reservations =
                reservationService.getMyReservations(
                        principal.getClubId(),
                        principal.getUserId()
                );

        return ResponseEntity.ok(reservations);
    }
}
