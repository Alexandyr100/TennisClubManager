package com.tennisclub.tennis_club_manager.training.individual;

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
class IndividualTrainingControllerTest {

    @Mock
    private IndividualTrainingService trainingService;

    @InjectMocks
    private IndividualTrainingController controller;

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final UUID trainingId = UUID.randomUUID();

    private final LocalDate futureDate =
            LocalDate.now().plusDays(30);

    private Authentication authentication(
            UUID userId,
            String role
    ) {
        TrainingPrincipal principal = new TrainingPrincipal() {

            @Override
            public UUID getUserId() {
                return userId;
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
                        new SimpleGrantedAuthority("ROLE_" + role)
                )
        );
    }

    private IndividualTraining slot() {
        return new IndividualTraining(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    private CreateIndividualTrainingSlotRequest createRequest() {
        return new CreateIndividualTrainingSlotRequest(
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    private UpdateIndividualTrainingRequest updateRequest() {
        return new UpdateIndividualTrainingRequest(
                futureDate.plusDays(1),
                LocalTime.of(14, 0),
                LocalTime.of(15, 0)
        );
    }

    private void assertStatus(
            HttpStatus expected,
            Runnable action
    ) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                action::run
        );

        assertEquals(expected, exception.getStatusCode());
    }

    @Test
    void shouldCreateSlotWithCreatedStatus() {

        CreateIndividualTrainingSlotRequest request = createRequest();

        when(trainingService.createSlot(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenReturn(slot());

        ResponseEntity<IndividualTrainingResponse> response =
                controller.createSlot(
                        request,
                        authentication(coachId, "COACH")
                );

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                response.getBody().status()
        );
        assertEquals(coachId, response.getBody().coachId());
        assertNull(response.getBody().playerId());
    }

    @Test
    void shouldReturnBadRequestForInvalidSlot() {

        CreateIndividualTrainingSlotRequest request =
                new CreateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0)
                );

        when(trainingService.createSlot(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IllegalArgumentException(
                        "End time must be after start time"
                )
        );

        assertStatus(
                HttpStatus.BAD_REQUEST,
                () -> controller.createSlot(
                        request,
                        authentication(coachId, "COACH")
                )
        );
    }

    @Test
    void shouldReturnConflictForOverlappingSlot() {

        CreateIndividualTrainingSlotRequest request = createRequest();

        when(trainingService.createSlot(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IllegalStateException(
                        "Coach already has an overlapping individual training slot"
                )
        );

        assertStatus(
                HttpStatus.CONFLICT,
                () -> controller.createSlot(
                        request,
                        authentication(coachId, "COACH")
                )
        );
    }

    @Test
    void shouldRejectPlayerCreatingSlot() {

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> controller.createSlot(
                        createRequest(),
                        authentication(playerId, "PLAYER")
                )
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectUnauthenticatedSlotCreation() {

        assertStatus(
                HttpStatus.UNAUTHORIZED,
                () -> controller.createSlot(createRequest(), null)
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldReturnAvailableSlotsByDate() {

        when(trainingService.getAvailableSlotsByDate(
                clubId,
                futureDate
        )).thenReturn(List.of(slot()));

        ResponseEntity<List<IndividualTrainingResponse>> response =
                controller.getAvailableSlots(
                        futureDate,
                        null,
                        authentication(playerId, "PLAYER")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals(coachId, response.getBody().get(0).coachId());
    }

    @Test
    void shouldReturnAvailableSlotsForCoach() {

        when(trainingService.getAvailableSlotsForCoach(
                clubId,
                coachId,
                futureDate
        )).thenReturn(List.of(slot()));

        ResponseEntity<List<IndividualTrainingResponse>> response =
                controller.getAvailableSlots(
                        futureDate,
                        coachId,
                        authentication(playerId, "PLAYER")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());

        verify(trainingService, never())
                .getAvailableSlotsByDate(clubId, futureDate);
    }

    @Test
    void shouldReturnEmptyListWhenNoSlotsAvailable() {

        when(trainingService.getAvailableSlotsByDate(
                clubId,
                futureDate
        )).thenReturn(List.of());

        ResponseEntity<List<IndividualTrainingResponse>> response =
                controller.getAvailableSlots(
                        futureDate,
                        null,
                        authentication(UUID.randomUUID(), "ADMIN")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test
    void shouldRejectUserWithoutClubContext() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "coach",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_COACH"))
                );

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> controller.getAvailableSlots(
                        futureDate,
                        null,
                        authentication
                )
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldUpdateSlotWithOkStatus() {

        UpdateIndividualTrainingRequest request = updateRequest();

        IndividualTraining training = slot();
        training.reschedule(
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        );

        when(trainingService.updateSlot(
                clubId,
                coachId,
                trainingId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenReturn(training);

        ResponseEntity<IndividualTrainingResponse> response =
                controller.updateSlot(
                        trainingId,
                        request,
                        authentication(coachId, "COACH")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                request.scheduledDate(),
                response.getBody().scheduledDate()
        );
        assertEquals(
                request.startTime(),
                response.getBody().startTime()
        );
    }

    @Test
    void shouldReturnConflictWhenUpdatingBookedSlot() {

        UpdateIndividualTrainingRequest request = updateRequest();

        when(trainingService.updateSlot(
                clubId,
                coachId,
                trainingId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IllegalStateException(
                        "Training slot has an active booking"
                )
        );

        assertStatus(
                HttpStatus.CONFLICT,
                () -> controller.updateSlot(
                        trainingId,
                        request,
                        authentication(coachId, "COACH")
                )
        );
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingForeignSlot() {

        UpdateIndividualTrainingRequest request = updateRequest();

        when(trainingService.updateSlot(
                clubId,
                coachId,
                trainingId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> controller.updateSlot(
                        trainingId,
                        request,
                        authentication(coachId, "COACH")
                )
        );
    }

    @Test
    void shouldRejectPlayerUpdatingSlot() {

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> controller.updateSlot(
                        trainingId,
                        updateRequest(),
                        authentication(playerId, "PLAYER")
                )
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldBookSlotWithOkStatus() {

        IndividualTraining training = slot();
        training.book(playerId);

        when(trainingService.bookSlot(
                clubId,
                trainingId,
                playerId
        )).thenReturn(training);

        ResponseEntity<IndividualTrainingResponse> response =
                controller.bookSlot(
                        trainingId,
                        authentication(playerId, "PLAYER")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                IndividualTraining.TrainingStatus.booked,
                response.getBody().status()
        );
        assertEquals(playerId, response.getBody().playerId());
    }

    @Test
    void shouldReturnNotFoundWhenBookingMissingSlot() {

        when(trainingService.bookSlot(
                clubId,
                trainingId,
                playerId
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> controller.bookSlot(
                        trainingId,
                        authentication(playerId, "PLAYER")
                )
        );
    }

    @Test
    void shouldReturnConflictWhenSlotAlreadyBooked() {

        when(trainingService.bookSlot(
                clubId,
                trainingId,
                playerId
        )).thenThrow(
                new IllegalStateException(
                        "Training slot is not available"
                )
        );

        assertStatus(
                HttpStatus.CONFLICT,
                () -> controller.bookSlot(
                        trainingId,
                        authentication(playerId, "PLAYER")
                )
        );
    }

    @Test
    void shouldRejectCoachBookingSlot() {

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> controller.bookSlot(
                        trainingId,
                        authentication(coachId, "COACH")
                )
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectUnauthenticatedBooking() {

        assertStatus(
                HttpStatus.UNAUTHORIZED,
                () -> controller.bookSlot(trainingId, null)
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldCancelBookingAsPlayer() {

        when(trainingService.cancelBooking(
                clubId,
                trainingId,
                playerId,
                false
        )).thenReturn(slot());

        ResponseEntity<IndividualTrainingResponse> response =
                controller.cancelBooking(
                        trainingId,
                        authentication(playerId, "PLAYER")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                IndividualTraining.TrainingStatus.available,
                response.getBody().status()
        );
        assertNull(response.getBody().playerId());
    }

    @Test
    void shouldCancelBookingAsCoach() {

        when(trainingService.cancelBooking(
                clubId,
                trainingId,
                coachId,
                true
        )).thenReturn(slot());

        ResponseEntity<IndividualTrainingResponse> response =
                controller.cancelBooking(
                        trainingId,
                        authentication(coachId, "COACH")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(trainingService).cancelBooking(
                clubId,
                trainingId,
                coachId,
                true
        );
    }

    @Test
    void shouldReturnNotFoundWhenCancellingAnotherPlayersBooking() {

        when(trainingService.cancelBooking(
                clubId,
                trainingId,
                playerId,
                false
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Active booking not found for this user"
                )
        );

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> controller.cancelBooking(
                        trainingId,
                        authentication(playerId, "PLAYER")
                )
        );
    }

    @Test
    void shouldReturnConflictWhenCancellingStartedTraining() {

        when(trainingService.cancelBooking(
                clubId,
                trainingId,
                playerId,
                false
        )).thenThrow(
                new IllegalStateException(
                        "Training slot has already started"
                )
        );

        assertStatus(
                HttpStatus.CONFLICT,
                () -> controller.cancelBooking(
                        trainingId,
                        authentication(playerId, "PLAYER")
                )
        );
    }

    @Test
    void shouldRejectAdminCancellingBooking() {

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> controller.cancelBooking(
                        trainingId,
                        authentication(UUID.randomUUID(), "ADMIN")
                )
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectUnauthenticatedCancellation() {

        assertStatus(
                HttpStatus.UNAUTHORIZED,
                () -> controller.cancelBooking(trainingId, null)
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldSoftDeleteSlotWithOkStatus() {

        IndividualTraining training = slot();
        training.cancel();

        when(trainingService.cancelSlot(
                clubId,
                coachId,
                trainingId
        )).thenReturn(training);

        ResponseEntity<IndividualTrainingResponse> response =
                controller.cancelSlot(
                        trainingId,
                        authentication(coachId, "COACH")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                IndividualTraining.TrainingStatus.cancelled,
                response.getBody().status()
        );
    }

    @Test
    void shouldRejectUnauthenticatedSlotDeletion() {

        assertStatus(
                HttpStatus.UNAUTHORIZED,
                () -> controller.cancelSlot(trainingId, null)
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectPlayerDeletingSlot() {

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> controller.cancelSlot(
                        trainingId,
                        authentication(playerId, "PLAYER")
                )
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldReturnNotFoundWhenDeletingMissingSlot() {

        when(trainingService.cancelSlot(
                clubId,
                coachId,
                trainingId
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> controller.cancelSlot(
                        trainingId,
                        authentication(coachId, "COACH")
                )
        );
    }

    @Test
    void shouldReturnConflictWhenDeletingBookedSlot() {

        when(trainingService.cancelSlot(
                clubId,
                coachId,
                trainingId
        )).thenThrow(
                new IllegalStateException(
                        "Only available training slots can be cancelled"
                )
        );

        assertStatus(
                HttpStatus.CONFLICT,
                () -> controller.cancelSlot(
                        trainingId,
                        authentication(coachId, "COACH")
                )
        );
    }
}
