
package com.tennisclub.tennis_club_manager.training.group;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.tennisclub.tennis_club_manager.training.TrainingPrincipal;

import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/group-trainings")
public class GroupTrainingController {

    private final GroupTrainingService trainingService;

    public GroupTrainingController(
            GroupTrainingService trainingService
    ) {
        this.trainingService = trainingService;
    }

    @PostMapping
    public ResponseEntity<GroupTrainingResponse>
    createTraining(
            @Valid @RequestBody CreateGroupTrainingRequest request,
            Authentication authentication
    ) {
        UUID clubId = requireAdminClubId(authentication);

        try {
            GroupTraining training =
                    trainingService.createGroupTraining(
                            clubId,
                            request.coachId(),
                            request.scheduledDate(),
                            request.startTime(),
                            request.endTime(),
                            request.level()
                    );

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(toResponse(training));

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

    @PostMapping("/{id}/enroll")
    public ResponseEntity<GroupEnrollmentResponse> enroll(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePlayerPrincipal(authentication);

        try {
            GroupEnrollment enrollment =
                    trainingService.enrollPlayer(
                            principal.getClubId(),
                            trainingId,
                            principal.getUserId()
                    );

            return ResponseEntity.ok(
                    GroupEnrollmentResponse.from(enrollment)
            );

        } catch (GroupTrainingNotFoundException exception) {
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


    @PostMapping("/{id}/cancel-enrollment")
    public ResponseEntity<GroupEnrollmentResponse>
    cancelEnrollment(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        TrainingPrincipal principal =
                requirePlayerPrincipal(authentication);

        try {
            GroupEnrollment enrollment =
                    trainingService.cancelEnrollment(
                            principal.getClubId(),
                            trainingId,
                            principal.getUserId()
                    );

            return ResponseEntity.ok(
                    GroupEnrollmentResponse.from(enrollment)
            );

        } catch (GroupTrainingNotFoundException |
                 GroupEnrollmentNotFoundException exception) {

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

    private UUID requireAdminClubId(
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

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN")
                                || authority.getAuthority().equals("ADMIN")
                );

        if (!isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrator role required"
            );
        }

        if (!(authentication.getPrincipal()
                instanceof TrainingPrincipal principal)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Training user context is not configured"
            );
        }

        UUID clubId = principal.getClubId();

        if (clubId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Club context is missing"
            );
        }

        return clubId;
    }


    private TrainingPrincipal requirePlayerPrincipal(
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

        boolean isPlayer = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_PLAYER")
                                || authority.getAuthority().equals("PLAYER")
                );

        if (!isPlayer) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Player role required"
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

    @DeleteMapping("/{id}")
    public ResponseEntity<GroupTrainingResponse> cancelTraining(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        UUID clubId = requireAdminClubId(authentication);

        try {

            GroupTraining training =
                    trainingService.cancelGroupTraining(
                            clubId,
                            trainingId
                    );

            return ResponseEntity.ok(
                    toResponse(training)
            );

        } catch (GroupTrainingNotFoundException exception) {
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
    public ResponseEntity<GroupTrainingResponse> updateTraining(
            @PathVariable("id") UUID trainingId,
            @Valid @RequestBody UpdateGroupTrainingRequest request,
            Authentication authentication
    ) {
        UUID clubId = requireAdminClubId(authentication);

        try {
            GroupTraining training =
                    trainingService.updateGroupTraining(
                            clubId,
                            trainingId,
                            request.coachId(),
                            request.scheduledDate(),
                            request.startTime(),
                            request.endTime(),
                            request.level()
                    );

            return ResponseEntity.ok(
                    toResponse(training)
            );

        } catch (GroupTrainingNotFoundException exception) {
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

    @GetMapping
    public ResponseEntity<List<GroupTrainingResponse>>
    getScheduledTrainings(
            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,
            Authentication authentication
    ) {
        UUID clubId = requireAuthenticatedClubId(
                authentication
        );

        boolean isPlayer = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_PLAYER".equals(
                                authority.getAuthority()
                        )
                );

        List<GroupTrainingResponse> response;

        if (isPlayer) {
            TrainingPrincipal principal =
                    (TrainingPrincipal) authentication.getPrincipal();

            UUID playerId = principal.getUserId();

            response =
                    trainingService.getDetailedScheduledTrainingsByDate(
                            clubId,
                            date,
                            playerId
                    );
        } else {
            response =
                    trainingService.getDetailedScheduledTrainingsByDate(
                            clubId,
                            date
                    );
        }

        return ResponseEntity.ok(response);
    }

    private GroupTrainingResponse toResponse(
            GroupTraining training
    ) {
        return GroupTrainingResponse.from(
                training,
                trainingService.personNames(
                        training.getClubId(),
                        List.of(training.getCoachId())
                )
        );
    }

    @GetMapping("/range")
    public ResponseEntity<List<GroupTrainingResponse>>
    getScheduledTrainingsByDateRange(
            @RequestParam("startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam("endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            Authentication authentication
    ) {
        UUID clubId = requireAuthenticatedClubId(authentication);

        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date must not be before start date"
            );
        }

        boolean isPlayer = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_PLAYER".equals(authority.getAuthority())
                );

        List<GroupTrainingResponse> response;

        if (isPlayer) {
            TrainingPrincipal principal =
                    (TrainingPrincipal) authentication.getPrincipal();

            UUID playerId = principal.getUserId();

            if (playerId == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Player identity required"
                );
            }

            response =
                    trainingService.getDetailedScheduledTrainingsByDateRange(
                            clubId,
                            startDate,
                            endDate,
                            playerId
                    );
        } else {
            response =
                    trainingService.getDetailedScheduledTrainingsByDateRange(
                            clubId,
                            startDate,
                            endDate
                    );
        }

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/participants")
    public ResponseEntity<GroupTrainingParticipantsResponse>
    getParticipants(
            @PathVariable("id") UUID trainingId,
            Authentication authentication
    ) {
        UUID clubId = requireAuthenticatedClubId(authentication);

        try {
            GroupTrainingParticipantsResponse response =
                    trainingService.getParticipants(
                            clubId,
                            trainingId
                    );

            return ResponseEntity.ok(response);

        } catch (GroupTrainingNotFoundException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    exception.getMessage(),
                    exception
            );
        }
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

        boolean hasAllowedRole = authentication
                .getAuthorities()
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
