
package com.tennisclub.tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import com.tennisclub.tennis_club_manager.training.TrainingPrincipal;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GroupTrainingControllerTest {

    @Mock
    private GroupTrainingService trainingService;

    @InjectMocks
    private GroupTrainingController controller;

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();

    private CreateGroupTrainingRequest createRequest() {
        return new CreateGroupTrainingRequest(
                coachId,
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );
    }

    private Authentication adminAuthentication() {

        TrainingPrincipal principal = new TrainingPrincipal() {
            @Override
            public UUID getUserId() {
                return UUID.randomUUID();
            }

            @Override
            public UUID getClubId() {
                return clubId;
            }
        };

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
    }

    @Test
    void shouldCreateGroupTrainingSuccessfully() {

        CreateGroupTrainingRequest request = createRequest();

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        );

        when(trainingService.createGroupTraining(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenReturn(training);

        ResponseEntity<GroupTrainingResponse> response =
                controller.createTraining(
                        request,
                        adminAuthentication()
                );

        assertEquals(
                HttpStatus.CREATED,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                coachId,
                response.getBody().coachId()
        );

        assertEquals(
                clubId,
                response.getBody().clubId()
        );

        assertEquals(
                GroupTraining.TrainingStatus.scheduled,
                response.getBody().status()
        );

        verify(trainingService).createGroupTraining(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        );
    }

    @Test
    void shouldReturnConflictForOverlappingTraining() {

        CreateGroupTrainingRequest request = createRequest();

        when(trainingService.createGroupTraining(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenThrow(new IllegalStateException(
                "Coach already has an overlapping training"
        ));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createTraining(
                                request,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldReturnBadRequestForInvalidTraining() {

        CreateGroupTrainingRequest request = createRequest();

        when(trainingService.createGroupTraining(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenThrow(new IllegalArgumentException(
                "Invalid training data"
        ));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createTraining(
                                request,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnauthenticatedUser() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createTraining(
                                createRequest(),
                                null
                        )
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectPlayerWithoutAdminRole() {

        Authentication playerAuthentication =
                new UsernamePasswordAuthenticationToken(
                        "player",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_PLAYER")
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createTraining(
                                createRequest(),
                                playerAuthentication
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectAdminWithoutTrainingPrincipal() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "admin",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createTraining(
                                createRequest(),
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }


    private Authentication playerAuthentication(UUID playerId) {

        TrainingPrincipal principal = new TrainingPrincipal() {

            @Override
            public UUID getUserId() {
                return playerId;
            }

            @Override
            public UUID getClubId() {
                return clubId;
            }
        };

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(
                        new SimpleGrantedAuthority("ROLE_PLAYER")
                )
        );
    }

    @Test
    void shouldEnrollPlayerAsMain() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        GroupEnrollment enrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        when(trainingService.enrollPlayer(
                clubId, trainingId, playerId
        )).thenReturn(enrollment);

        ResponseEntity<GroupEnrollmentResponse> response =
                controller.enroll(
                        trainingId,
                        playerAuthentication(playerId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                response.getBody().status()
        );

        assertNull(response.getBody().queuePosition());

        verify(trainingService).enrollPlayer(
                clubId, trainingId, playerId
        );
    }

    @Test
    void shouldEnrollPlayerAsReserve() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        GroupEnrollment enrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        when(trainingService.enrollPlayer(
                clubId, trainingId, playerId
        )).thenReturn(enrollment);

        ResponseEntity<GroupEnrollmentResponse> response =
                controller.enroll(
                        trainingId,
                        playerAuthentication(playerId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                response.getBody().status()
        );

        assertEquals(1, response.getBody().queuePosition());
    }

    @Test
    void shouldCancelEnrollmentSuccessfully() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        GroupEnrollment enrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        enrollment.cancel();

        when(trainingService.cancelEnrollment(
                clubId, trainingId, playerId
        )).thenReturn(enrollment);

        ResponseEntity<GroupEnrollmentResponse> response =
                controller.cancelEnrollment(
                        trainingId,
                        playerAuthentication(playerId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                response.getBody().status()
        );

        verify(trainingService).cancelEnrollment(
                clubId, trainingId, playerId
        );
    }

    @Test
    void shouldRejectDuplicateEnrollment() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.enrollPlayer(
                clubId, trainingId, playerId
        )).thenThrow(new IllegalStateException(
                "Player is already enrolled"
        ));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.enroll(
                                trainingId,
                                playerAuthentication(playerId)
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnauthenticatedEnrollment() {

        UUID trainingId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.enroll(trainingId, null)
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectAdminEnrollment() {

        UUID trainingId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.enroll(
                                trainingId,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldReturnNotFoundWhenCancellingWithoutEnrollment() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.cancelEnrollment(
                clubId, trainingId, playerId
        )).thenThrow(new GroupEnrollmentNotFoundException());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelEnrollment(
                                trainingId,
                                playerAuthentication(playerId)
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    // 14. Unauthenticated users cannot cancel
    @Test
    void shouldRejectUnauthenticatedCancellation() {

        UUID trainingId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelEnrollment(
                                trainingId,
                                null
                        )
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldCancelGroupTrainingSuccessfully() {

        UUID trainingId = UUID.randomUUID();

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                LocalDate.now().plusDays(30),
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        training.cancel();

        when(trainingService.cancelGroupTraining(
                clubId, trainingId
        )).thenReturn(training);

        ResponseEntity<GroupTrainingResponse> response =
                controller.cancelTraining(
                        trainingId,
                        adminAuthentication()
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                GroupTraining.TrainingStatus.cancelled,
                response.getBody().status()
        );

        verify(trainingService).cancelGroupTraining(
                clubId, trainingId
        );
    }

    @Test
    void shouldReturnNotFoundWhenCancellingMissingTraining() {

        UUID trainingId = UUID.randomUUID();

        when(trainingService.cancelGroupTraining(
                clubId, trainingId
        )).thenThrow(
                new GroupTrainingNotFoundException()
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelTraining(
                                trainingId,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldReturnConflictWhenTrainingAlreadyCancelled() {

        UUID trainingId = UUID.randomUUID();

        when(trainingService.cancelGroupTraining(
                clubId, trainingId
        )).thenThrow(
                new IllegalStateException(
                        "Training is already cancelled"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelTraining(
                                trainingId,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnauthenticatedTrainingCancellation() {

        UUID trainingId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelTraining(
                                trainingId,
                                null
                        )
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectPlayerCancellingGroupTraining() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelTraining(
                                trainingId,
                                playerAuthentication(playerId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }


    @Test
    void shouldUpdateGroupTrainingSuccessfully() {

        UUID trainingId = UUID.randomUUID();
        UUID newCoachId = UUID.randomUUID();
        LocalDate newDate = LocalDate.now().plusDays(40);

        UpdateGroupTrainingRequest request =
                new UpdateGroupTrainingRequest(
                        newCoachId,
                        newDate,
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 30),
                        "INTERMEDIATE"
                );

        GroupTraining updatedTraining = new GroupTraining(
                clubId,
                newCoachId,
                newDate,
                request.startTime(),
                request.endTime(),
                request.level()
        );

        when(trainingService.updateGroupTraining(
                clubId,
                trainingId,
                newCoachId,
                newDate,
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenReturn(updatedTraining);

        ResponseEntity<GroupTrainingResponse> response =
                controller.updateTraining(
                        trainingId,
                        request,
                        adminAuthentication()
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                newCoachId,
                response.getBody().coachId()
        );

        assertEquals(
                newDate,
                response.getBody().scheduledDate()
        );

        assertEquals(
                LocalTime.of(12, 0),
                response.getBody().startTime()
        );

        assertEquals(
                LocalTime.of(13, 30),
                response.getBody().endTime()
        );

        assertEquals(
                "INTERMEDIATE",
                response.getBody().level()
        );

        verify(trainingService).updateGroupTraining(
                clubId,
                trainingId,
                newCoachId,
                newDate,
                request.startTime(),
                request.endTime(),
                request.level()
        );
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingMissingTraining() {

        UUID trainingId = UUID.randomUUID();

        UpdateGroupTrainingRequest request =
                new UpdateGroupTrainingRequest(
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 30),
                        "BEGINNER"
                );

        when(trainingService.updateGroupTraining(
                clubId,
                trainingId,
                request.coachId(),
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenThrow(new GroupTrainingNotFoundException());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateTraining(
                                trainingId,
                                request,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldReturnBadRequestForInvalidUpdate() {

        UUID trainingId = UUID.randomUUID();

        UpdateGroupTrainingRequest request =
                new UpdateGroupTrainingRequest(
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                );

        when(trainingService.updateGroupTraining(
                clubId,
                trainingId,
                request.coachId(),
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenThrow(
                new IllegalArgumentException(
                        "End time must be after start time"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateTraining(
                                trainingId,
                                request,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldReturnConflictWhenUpdatingTraining() {

        UUID trainingId = UUID.randomUUID();

        UpdateGroupTrainingRequest request =
                new UpdateGroupTrainingRequest(
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0),
                        "INTERMEDIATE"
                );

        when(trainingService.updateGroupTraining(
                clubId,
                trainingId,
                request.coachId(),
                request.scheduledDate(),
                request.startTime(),
                request.endTime(),
                request.level()
        )).thenThrow(
                new IllegalStateException(
                        "Coach already has an overlapping training"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateTraining(
                                trainingId,
                                request,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnauthenticatedTrainingUpdate() {

        UUID trainingId = UUID.randomUUID();

        UpdateGroupTrainingRequest request =
                new UpdateGroupTrainingRequest(
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 30),
                        "BEGINNER"
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateTraining(
                                trainingId,
                                request,
                                null
                        )
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectPlayerUpdatingGroupTraining() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        UpdateGroupTrainingRequest request =
                new UpdateGroupTrainingRequest(
                        coachId,
                        LocalDate.now().plusDays(30),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 30),
                        "BEGINNER"
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateTraining(
                                trainingId,
                                request,
                                playerAuthentication(playerId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }


    private Authentication coachAuthentication() {

        TrainingPrincipal principal = new TrainingPrincipal() {

            @Override
            public UUID getUserId() {
                return UUID.randomUUID();
            }

            @Override
            public UUID getClubId() {
                return clubId;
            }
        };

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(
                        new SimpleGrantedAuthority("ROLE_COACH")
                )
        );
    }

    @Test
    void shouldReturnScheduledTrainingsForPlayer() {

        LocalDate date = LocalDate.now().plusDays(30);
        UUID playerId = UUID.randomUUID();

        GroupTraining first = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(9, 0),
                LocalTime.of(10, 30),
                "BEGINNER"
        );

        GroupTraining second = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 30),
                "INTERMEDIATE"
        );

        when(trainingService.getDetailedScheduledTrainingsByDate(
                clubId,
                date,
                playerId
        )).thenReturn(List.of(
                GroupTrainingResponse.from(first),
                GroupTrainingResponse.from(second)
        ));

        ResponseEntity<List<GroupTrainingResponse>> response =
                controller.getScheduledTrainings(
                        date,
                        playerAuthentication(playerId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().size());

        assertEquals(
                "BEGINNER",
                response.getBody().get(0).level()
        );

        assertEquals(
                "INTERMEDIATE",
                response.getBody().get(1).level()
        );

        verify(trainingService)
                .getDetailedScheduledTrainingsByDate(
                        clubId,
                        date,
                        playerId
                );
    }

    @Test
    void shouldAllowAdminToViewTrainings() {

        LocalDate date = LocalDate.now().plusDays(30);

        when(trainingService.getDetailedScheduledTrainingsByDate(
                clubId, date
        )).thenReturn(List.of());

        ResponseEntity<List<GroupTrainingResponse>> response =
                controller.getScheduledTrainings(
                        date,
                        adminAuthentication()
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());


        verify(trainingService)
                .getDetailedScheduledTrainingsByDate(clubId, date);
    }

    @Test
    void shouldAllowCoachToViewTrainings() {

        LocalDate date = LocalDate.now().plusDays(30);

        when(trainingService.getDetailedScheduledTrainingsByDate(
                clubId, date
        )).thenReturn(List.of());

        ResponseEntity<List<GroupTrainingResponse>> response =
                controller.getScheduledTrainings(
                        date,
                        coachAuthentication()
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());

        verify(trainingService)
                .getDetailedScheduledTrainingsByDate(clubId, date);
    }

    @Test
    void shouldReturnEmptyListWhenNoTrainings() {

        LocalDate date = LocalDate.now().plusDays(30);
        UUID playerId = UUID.randomUUID();

        when(trainingService.getDetailedScheduledTrainingsByDate(
                clubId,
                date,
                playerId
        )).thenReturn(List.of());

        ResponseEntity<List<GroupTrainingResponse>> response =
                controller.getScheduledTrainings(
                        date,
                        playerAuthentication(playerId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test
    void shouldRejectUnauthenticatedTrainingView() {

        LocalDate date = LocalDate.now().plusDays(30);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getScheduledTrainings(
                                date,
                                null
                        )
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectTrainingViewWithoutClubContext() {

        LocalDate date = LocalDate.now().plusDays(30);

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "player",
                        null,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_PLAYER"
                                )
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getScheduledTrainings(
                                date,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldReturnParticipantsSuccessfully() {

        UUID trainingId = UUID.randomUUID();

        GroupEnrollmentResponse mainPlayer =
                new GroupEnrollmentResponse(
                        UUID.randomUUID(),
                        trainingId,
                        UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.main,
                        null,
                        "Петър Иванов"
                );

        GroupEnrollmentResponse reserve =
                new GroupEnrollmentResponse(
                        UUID.randomUUID(),
                        trainingId,
                        UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve,
                        1,
                        "Мария Тодорова"
                );

        GroupTrainingParticipantsResponse expected =
                new GroupTrainingParticipantsResponse(
                        trainingId,
                        List.of(mainPlayer),
                        List.of(reserve),
                        3,
                        3
                );

        when(trainingService.getParticipants(
                clubId, trainingId
        )).thenReturn(expected);

        ResponseEntity<GroupTrainingParticipantsResponse> response =
                controller.getParticipants(
                        trainingId,
                        playerAuthentication(UUID.randomUUID())
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                trainingId,
                response.getBody().trainingId()
        );

        assertEquals(
                1,
                response.getBody().mainPlayers().size()
        );

        assertEquals(
                1,
                response.getBody().reserves().size()
        );

        assertEquals(
                3,
                response.getBody().freeMainSlots()
        );

        assertEquals(
                3,
                response.getBody().freeReserveSlots()
        );

        assertEquals(
                1,
                response.getBody().reserves()
                        .get(0).queuePosition()
        );

        verify(trainingService).getParticipants(
                clubId, trainingId
        );
    }

    @Test
    void shouldReturnEmptyParticipantsForCoach() {

        UUID trainingId = UUID.randomUUID();

        GroupTrainingParticipantsResponse expected =
                new GroupTrainingParticipantsResponse(
                        trainingId,
                        List.of(),
                        List.of(),
                        4,
                        4
                );

        when(trainingService.getParticipants(
                clubId, trainingId
        )).thenReturn(expected);

        ResponseEntity<GroupTrainingParticipantsResponse> response =
                controller.getParticipants(
                        trainingId,
                        coachAuthentication()
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertTrue(
                response.getBody().mainPlayers().isEmpty()
        );

        assertTrue(
                response.getBody().reserves().isEmpty()
        );

        assertEquals(
                4,
                response.getBody().freeMainSlots()
        );

        assertEquals(
                4,
                response.getBody().freeReserveSlots()
        );
    }

    @Test
    void shouldReturnNotFoundForMissingParticipantsTraining() {

        UUID trainingId = UUID.randomUUID();

        when(trainingService.getParticipants(
                clubId, trainingId
        )).thenThrow(
                new GroupTrainingNotFoundException()
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getParticipants(
                                trainingId,
                                adminAuthentication()
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnauthenticatedParticipantsRequest() {

        UUID trainingId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getParticipants(
                                trainingId,
                                null
                        )
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectParticipantsWithoutClubContext() {

        UUID trainingId = UUID.randomUUID();

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "player",
                        null,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_PLAYER"
                                )
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getParticipants(
                                trainingId,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldReturnNotFoundWhenEnrollingMissingTraining() {
        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.enrollPlayer(
                clubId, trainingId, playerId
        )).thenThrow(new GroupTrainingNotFoundException());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.enroll(
                        trainingId,
                        playerAuthentication(playerId)
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(trainingService).enrollPlayer(
                clubId, trainingId, playerId
        );
    }

    @Test
    void shouldReturnNotFoundWhenCancellingEnrollmentForMissingTraining() {
        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.cancelEnrollment(
                clubId, trainingId, playerId
        )).thenThrow(new GroupTrainingNotFoundException());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.cancelEnrollment(
                        trainingId,
                        playerAuthentication(playerId)
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(trainingService).cancelEnrollment(
                clubId, trainingId, playerId
        );
    }

    @Test
    void shouldReturnReserveStatusAndPositionForAuthenticatedPlayer() {
        UUID playerId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                "BEGINNER"
        );

        GroupTrainingResponse detailedResponse =
                GroupTrainingResponse.from(
                        training,
                        "Ivan",
                        "Petrov",
                        4L,
                        2L,
                        GroupEnrollment.EnrollmentStatus.reserve,
                        2
                );

        when(trainingService.getDetailedScheduledTrainingsByDate(
                clubId,
                date,
                playerId
        )).thenReturn(List.of(detailedResponse));

        ResponseEntity<List<GroupTrainingResponse>> response =
                controller.getScheduledTrainings(
                        date,
                        playerAuthentication(playerId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());

        GroupTrainingResponse result = response.getBody().get(0);

        assertEquals("Ivan", result.coachFirstName());
        assertEquals("Petrov", result.coachLastName());

        assertEquals(4L, result.mainPlayersCount());
        assertEquals(2L, result.reservePlayersCount());

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                result.myEnrollmentStatus()
        );

        assertEquals(2, result.myReservePosition());

        verify(trainingService).getDetailedScheduledTrainingsByDate(
                clubId,
                date,
                playerId
        );

        verify(trainingService, never())
                .getDetailedScheduledTrainingsByDate(clubId, date);
    }
}