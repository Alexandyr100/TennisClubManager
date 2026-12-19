
package com.tennisclub.tennis_club_manager.training.individual;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.tennisclub.tennis_club_manager.training.TrainingPrincipal;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@RestController
@RequestMapping("/api/individual-trainings")
public class IndividualTrainingController {

    private final IndividualTrainingService trainingService;

    public IndividualTrainingController(
            IndividualTrainingService trainingService
    ) {
        this.trainingService = trainingService;
    }

    @PostMapping("/slots")
    public ResponseEntity<IndividualTrainingResponse> createSlot(
            @Valid @RequestBody CreateIndividualTrainingSlotRequest request,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        IndividualTraining training = execute(() ->
                trainingService.createSlot(
                        principal.getClubId(),
                        principal.getUserId(),
                        request.scheduledDate(),
                        request.startTime(),
                        request.endTime()
                )
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(toResponse(principal, training));
    }

    @GetMapping
    public ResponseEntity<List<IndividualTrainingResponse>>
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

        List<IndividualTraining> trainings;

        if (coachId == null) {
            trainings = trainingService.getAvailableSlotsByDate(
                    principal.getClubId(),
                    date
            );
        } else {
            trainings = trainingService.getAvailableSlotsForCoach(
                    principal.getClubId(),
                    coachId,
                    date
            );
        }

        return ResponseEntity.ok(toResponses(principal, trainings));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<IndividualTrainingResponse>> getCoachSchedule(
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(
                        authentication,
                        "COACH"
                );

        List<IndividualTraining> trainings =
                trainingService.getCoachSchedule(
                        principal.getClubId(),
                        principal.getUserId()
                );

        return ResponseEntity.ok(toResponses(principal, trainings));
    }

    private IndividualTrainingResponse toResponse(
            TrainingPrincipal principal,
            IndividualTraining training
    ) {
        return IndividualTrainingResponse.from(
                training,
                trainingService.personNames(principal.getClubId(), List.of(training))
        );
    }

    private List<IndividualTrainingResponse> toResponses(
            TrainingPrincipal principal,
            List<IndividualTraining> trainings
    ) {
        Map<UUID, String> names = trainingService.personNames(principal.getClubId(), trainings);
        return trainings.stream()
                .map(training -> IndividualTrainingResponse.from(training, names))
                .toList();
    }

    @PutMapping("/{id}")
    public ResponseEntity<IndividualTrainingResponse> updateSlot(
            @PathVariable("id") UUID trainingId,
            @Valid @RequestBody UpdateIndividualTrainingRequest request,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        IndividualTraining training = execute(() ->
                trainingService.updateSlot(
                        principal.getClubId(),
                        principal.getUserId(),
                        trainingId,
                        request.scheduledDate(),
                        request.startTime(),
                        request.endTime()
                )
        );

        return ResponseEntity.ok(
                toResponse(principal, training)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<IndividualTrainingResponse> cancelSlot(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "COACH");

        IndividualTraining training = execute(() ->
                trainingService.cancelSlot(
                        principal.getClubId(),
                        principal.getUserId(),
                        trainingId
                )
        );

        return ResponseEntity.ok(
                toResponse(principal, training)
        );
    }

    @PostMapping("/{id}/book")
    public ResponseEntity<IndividualTrainingResponse> bookSlot(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "PLAYER");

        IndividualTraining training = execute(() ->
                trainingService.bookSlot(
                        principal.getClubId(),
                        trainingId,
                        principal.getUserId()
                )
        );

        return ResponseEntity.ok(
                toResponse(principal, training)
        );
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<IndividualTrainingResponse> cancelBooking(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePrincipal(authentication, "PLAYER", "COACH");

        boolean asCoach = hasRole(authentication, "COACH");

        IndividualTraining training = execute(() ->
                trainingService.cancelBooking(
                        principal.getClubId(),
                        trainingId,
                        principal.getUserId(),
                        asCoach
                )
        );

        return ResponseEntity.ok(
                toResponse(principal, training)
        );
    }

    private IndividualTraining execute(
            Supplier<IndividualTraining> action
    ) {
        try {
            return action.get();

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

        if (!hasRole(authentication, allowedRoles)) {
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

    private static boolean hasRole(
            Authentication authentication,
            String... allowedRoles
    ) {
        return authentication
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
    }
}
