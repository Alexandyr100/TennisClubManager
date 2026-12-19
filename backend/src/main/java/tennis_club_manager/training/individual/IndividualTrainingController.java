
package tennis_club_manager.training.individual;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import tennis_club_manager.training.TrainingPrincipal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/individual-training-slots")
public class IndividualTrainingController {

    private final IndividualTrainingService trainingService;

    public IndividualTrainingController(
            IndividualTrainingService trainingService
    ) {
        this.trainingService = trainingService;
    }

    @PostMapping
    public ResponseEntity<IndividualTrainingSlotResponse> createSlot(
            @Valid @RequestBody CreateIndividualTrainingSlotRequest request,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        try {
            IndividualTrainingSlot slot =
                    trainingService.createSlot(
                            principal.getClubId(),
                            principal.getUserId(),
                            request.scheduledDate(),
                            request.startTime(),
                            request.endTime()
                    );

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(IndividualTrainingSlotResponse.from(slot));

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @GetMapping
    public ResponseEntity<List<IndividualTrainingSlotResponse>>
    getAvailableSlots(
            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,

            @RequestParam(value = "coachId", required = false)
            UUID coachId,

            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(
                        authentication,
                        "PLAYER",
                        "COACH",
                        "ADMIN"
                );

        List<IndividualTrainingSlot> slots;

        if (coachId == null) {
            slots = trainingService.getAvailableSlotsByDate(
                    principal.getClubId(),
                    date
            );
        } else {
            slots = trainingService.getAvailableSlotsForCoach(
                    principal.getClubId(),
                    coachId,
                    date
            );
        }

        List<IndividualTrainingSlotResponse> response =
                slots.stream()
                        .map(IndividualTrainingSlotResponse::from)
                        .toList();

        return ResponseEntity.ok(response);
    }

    private TrainingPrincipal requirePrincipal(
            Authentication authentication,
            String... allowedRoles
    ) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        boolean hasAllowedRole = authentication
                .getAuthorities()
                .stream()
                .anyMatch(authority -> {

                    String actualRole = authority.getAuthority();

                    for (String allowedRole : allowedRoles) {
                        if (actualRole.equals(allowedRole)
                                || actualRole.equals(
                                "ROLE_" + allowedRole
                        )) {
                            return true;
                        }
                    }

                    return false;
                });

        if (!hasAllowedRole) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Insufficient permissions"
            );
        }

        if (!(authentication.getPrincipal()
                instanceof TrainingPrincipal principal)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Training user context is not configured"
            );
        }

        if (principal.getUserId() == null
                || principal.getClubId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User or club context is missing"
            );
        }

        return principal;
    }

    @PostMapping("/{id}/book")
    public ResponseEntity<IndividualTrainingReservationResponse>
    bookSlot(
            @PathVariable("id") UUID slotId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "PLAYER");

        try {
            IndividualTrainingReservation reservation =
                    trainingService.bookSlot(
                            principal.getClubId(),
                            slotId,
                            principal.getUserId()
                    );

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(
                            IndividualTrainingReservationResponse
                                    .from(reservation)
                    );

        } catch (IndividualTrainingNotFoundException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @PostMapping("/{id}/cancel-reservation")
    public ResponseEntity<IndividualTrainingReservationResponse>
    cancelReservation(
            @PathVariable("id") UUID slotId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "PLAYER");

        try {
            IndividualTrainingReservation reservation =
                    trainingService.cancelReservation(
                            principal.getClubId(),
                            slotId,
                            principal.getUserId()
                    );

            return ResponseEntity.ok(
                    IndividualTrainingReservationResponse
                            .from(reservation)
            );

        } catch (IndividualTrainingNotFoundException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<IndividualTrainingSlotResponse>
    cancelSlot(
            @PathVariable("id") UUID slotId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        try {
            IndividualTrainingSlot slot =
                    trainingService.cancelSlot(
                            principal.getClubId(),
                            principal.getUserId(),
                            slotId
                    );

            return ResponseEntity.ok(
                    IndividualTrainingSlotResponse.from(slot)
            );

        } catch (IndividualTrainingNotFoundException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<IndividualTrainingSlotResponse> updateSlot(
            @PathVariable("id") UUID slotId,
            @Valid @RequestBody UpdateIndividualTrainingSlotRequest request,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        try {
            IndividualTrainingSlot updatedSlot =
                    trainingService.updateSlot(
                            principal.getClubId(),
                            principal.getUserId(),
                            slotId,
                            request.scheduledDate(),
                            request.startTime(),
                            request.endTime()
                    );

            return ResponseEntity.ok(
                    IndividualTrainingSlotResponse.from(updatedSlot)
            );

        } catch (IndividualTrainingNotFoundException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @PostMapping("/{id}/cancel-by-coach")
    public ResponseEntity<IndividualTrainingSlotResponse>
    cancelBookedSlotByCoach(
            @PathVariable("id") UUID slotId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        try {
            IndividualTrainingSlot cancelledSlot =
                    trainingService.cancelBookedSlotByCoach(
                            principal.getClubId(),
                            principal.getUserId(),
                            slotId
                    );

            return ResponseEntity.ok(
                    IndividualTrainingSlotResponse.from(cancelledSlot)
            );

        } catch (IndividualTrainingNotFoundException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage(),
                    exception
            );

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage(),
                    exception
            );
        }
    }

}

