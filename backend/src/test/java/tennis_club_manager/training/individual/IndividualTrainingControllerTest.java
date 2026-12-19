
package tennis_club_manager.training.individual;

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

import tennis_club_manager.training.TrainingPrincipal;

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

    private CreateIndividualTrainingSlotRequest createRequest() {
        return new CreateIndividualTrainingSlotRequest(
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );
    }

    @Test
    void shouldCreateSlotSuccessfully() {

        CreateIndividualTrainingSlotRequest request =
                createRequest();

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        futureDate,
                        request.startTime(),
                        request.endTime()
                );

        when(trainingService.createSlot(
                clubId,
                coachId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenReturn(slot);

        ResponseEntity<IndividualTrainingSlotResponse> response =
                controller.createSlot(
                        request,
                        authentication(coachId, "COACH")
                );

        assertEquals(
                HttpStatus.CREATED,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                response.getBody().status()
        );

        assertEquals(
                coachId,
                response.getBody().coachId()
        );

        verify(trainingService).createSlot(
                clubId,
                coachId,
                futureDate,
                request.startTime(),
                request.endTime()
        );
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

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createSlot(
                                request,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldReturnConflictForOverlappingSlot() {

        CreateIndividualTrainingSlotRequest request =
                createRequest();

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

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createSlot(
                                request,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectPlayerCreatingSlot() {

        CreateIndividualTrainingSlotRequest request =
                createRequest();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createSlot(
                                request,
                                authentication(
                                        UUID.randomUUID(),
                                        "PLAYER"
                                )
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectUnauthenticatedSlotCreation() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.createSlot(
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
    void shouldReturnAvailableSlotsByDate() {

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(9, 0),
                        LocalTime.of(10, 0)
                );

        when(trainingService.getAvailableSlotsByDate(
                clubId,
                futureDate
        )).thenReturn(List.of(slot));

        ResponseEntity<List<IndividualTrainingSlotResponse>> response =
                controller.getAvailableSlots(
                        futureDate,
                        null,
                        authentication(
                                UUID.randomUUID(),
                                "PLAYER"
                        )
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(1, response.getBody().size());

        assertEquals(
                coachId,
                response.getBody().get(0).coachId()
        );

        verify(trainingService).getAvailableSlotsByDate(
                clubId,
                futureDate
        );
    }

    @Test
    void shouldReturnAvailableSlotsForCoach() {

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(11, 0),
                        LocalTime.of(12, 0)
                );

        when(trainingService.getAvailableSlotsForCoach(
                clubId,
                coachId,
                futureDate
        )).thenReturn(List.of(slot));

        ResponseEntity<List<IndividualTrainingSlotResponse>> response =
                controller.getAvailableSlots(
                        futureDate,
                        coachId,
                        authentication(
                                UUID.randomUUID(),
                                "PLAYER"
                        )
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());

        assertEquals(
                coachId,
                response.getBody().get(0).coachId()
        );

        verify(trainingService).getAvailableSlotsForCoach(
                clubId,
                coachId,
                futureDate
        );

        verify(trainingService, never())
                .getAvailableSlotsByDate(
                        clubId,
                        futureDate
                );
    }

    @Test
    void shouldReturnEmptyListWhenNoSlotsAvailable() {

        when(trainingService.getAvailableSlotsByDate(
                clubId,
                futureDate
        )).thenReturn(List.of());

        ResponseEntity<List<IndividualTrainingSlotResponse>> response =
                controller.getAvailableSlots(
                        futureDate,
                        null,
                        authentication(coachId, "COACH")
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test
    void shouldRejectUserWithoutClubContext() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "coach",
                        null,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_COACH"
                                )
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getAvailableSlots(
                                futureDate,
                                null,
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
    void shouldBookSlotSuccessfully() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        playerId
                );

        when(trainingService.bookSlot(
                clubId,
                slotId,
                playerId
        )).thenReturn(reservation);

        ResponseEntity<IndividualTrainingReservationResponse> response =
                controller.bookSlot(
                        slotId,
                        authentication(playerId, "PLAYER")
                );

        assertEquals(
                HttpStatus.CREATED,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                slotId,
                response.getBody().slotId()
        );

        assertEquals(
                playerId,
                response.getBody().playerId()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                response.getBody().status()
        );

        verify(trainingService).bookSlot(
                clubId,
                slotId,
                playerId
        );
    }

    @Test
    void shouldCancelReservationSuccessfully() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        playerId
                );

        reservation.cancel();

        when(trainingService.cancelReservation(
                clubId,
                slotId,
                playerId
        )).thenReturn(reservation);

        ResponseEntity<IndividualTrainingReservationResponse> response =
                controller.cancelReservation(
                        slotId,
                        authentication(playerId, "PLAYER")
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                response.getBody().status()
        );

        assertNotNull(
                response.getBody().cancelledAt()
        );

        verify(trainingService).cancelReservation(
                clubId,
                slotId,
                playerId
        );
    }

    @Test
    void shouldReturnNotFoundWhenBookingMissingSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.bookSlot(
                clubId,
                slotId,
                playerId
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.bookSlot(
                                slotId,
                                authentication(playerId, "PLAYER")
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldReturnConflictWhenSlotAlreadyBooked() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.bookSlot(
                clubId,
                slotId,
                playerId
        )).thenThrow(
                new IllegalStateException(
                        "Training slot is not available"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.bookSlot(
                                slotId,
                                authentication(playerId, "PLAYER")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectCoachBookingSlot() {

        UUID slotId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.bookSlot(
                                slotId,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldRejectUnauthenticatedBooking() {

        UUID slotId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.bookSlot(
                                slotId,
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
    void shouldRejectCancellingAnotherPlayersReservation() {

        UUID slotId = UUID.randomUUID();
        UUID anotherPlayerId = UUID.randomUUID();

        when(trainingService.cancelReservation(
                clubId,
                slotId,
                anotherPlayerId
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Active reservation not found for this player"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelReservation(
                                slotId,
                                authentication(
                                        anotherPlayerId,
                                        "PLAYER"
                                )
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(trainingService).cancelReservation(
                clubId,
                slotId,
                anotherPlayerId
        );
    }

    @Test
    void shouldReturnConflictWhenCancellingStartedTraining() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        when(trainingService.cancelReservation(
                clubId,
                slotId,
                playerId
        )).thenThrow(
                new IllegalStateException(
                        "Training slot has already started"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelReservation(
                                slotId,
                                authentication(playerId, "PLAYER")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnauthenticatedCancellation() {

        UUID slotId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelReservation(
                                slotId,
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
    void shouldCancelSlotSuccessfully() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot = new IndividualTrainingSlot(
                clubId,
                coachId,
                futureDate,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        slot.cancel();

        when(trainingService.cancelSlot(
                clubId,
                coachId,
                slotId
        )).thenReturn(slot);

        ResponseEntity<IndividualTrainingSlotResponse> response =
                controller.cancelSlot(
                        slotId,
                        authentication(coachId, "COACH")
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                response.getBody().status()
        );

        assertEquals(
                coachId,
                response.getBody().coachId()
        );

        verify(trainingService).cancelSlot(
                clubId,
                coachId,
                slotId
        );
    }

    @Test
    void shouldRejectUnauthenticatedSlotCancellation() {

        UUID slotId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelSlot(
                                slotId,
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
    void shouldRejectPlayerCancellingSlot() {

        UUID slotId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelSlot(
                                slotId,
                                authentication(playerId, "PLAYER")
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void shouldReturnNotFoundWhenCancellingMissingSlot() {

        UUID slotId = UUID.randomUUID();

        when(trainingService.cancelSlot(
                clubId,
                coachId,
                slotId
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelSlot(
                                slotId,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(trainingService).cancelSlot(
                clubId,
                coachId,
                slotId
        );
    }

    @Test
    void shouldReturnConflictWhenCancellingBookedSlot() {

        UUID slotId = UUID.randomUUID();

        when(trainingService.cancelSlot(
                clubId,
                coachId,
                slotId
        )).thenThrow(
                new IllegalStateException(
                        "Only available training slots can be cancelled"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelSlot(
                                slotId,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(trainingService).cancelSlot(
                clubId,
                coachId,
                slotId
        );
    }

    @Test
    void updateSlot_shouldReturnOkWhenSuccessful() {

        UUID slotId = UUID.randomUUID();

        LocalDate newDate = futureDate.plusDays(2);
        LocalTime newStart = LocalTime.of(14, 0);
        LocalTime newEnd = LocalTime.of(15, 0);

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        newDate,
                        newStart,
                        newEnd
                );

        IndividualTrainingSlot updatedSlot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        newDate,
                        newStart,
                        newEnd
                );

        when(trainingService.updateSlot(
                clubId,
                coachId,
                slotId,
                newDate,
                newStart,
                newEnd
        )).thenReturn(updatedSlot);

        ResponseEntity<IndividualTrainingSlotResponse> response =
                controller.updateSlot(
                        slotId,
                        request,
                        authentication(coachId, "COACH")
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(coachId, response.getBody().coachId());
        assertEquals(newDate, response.getBody().scheduledDate());
        assertEquals(newStart, response.getBody().startTime());
        assertEquals(newEnd, response.getBody().endTime());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                response.getBody().status()
        );

        verify(trainingService).updateSlot(
                clubId,
                coachId,
                slotId,
                newDate,
                newStart,
                newEnd
        );
    }

    @Test
    void updateSlot_shouldRejectPlayerRole() {

        UUID slotId = UUID.randomUUID();

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                );

        Authentication playerAuthentication =
                authentication(UUID.randomUUID(), "PLAYER");

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateSlot(
                                slotId,
                                request,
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
    void updateSlot_shouldRejectUnauthenticatedUser() {

        UUID slotId = UUID.randomUUID();

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateSlot(
                                slotId,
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
    void updateSlot_shouldReturnNotFoundForMissingSlot() {

        UUID slotId = UUID.randomUUID();

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                );

        when(trainingService.updateSlot(
                clubId,
                coachId,
                slotId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateSlot(
                                slotId,
                                request,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void updateSlot_shouldReturnBadRequestForInvalidTimeRange() {

        UUID slotId = UUID.randomUUID();

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(16, 0),
                        LocalTime.of(15, 0)
                );

        when(trainingService.updateSlot(
                clubId,
                coachId,
                slotId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IllegalArgumentException(
                        "End time must be after start time"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateSlot(
                                slotId,
                                request,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }


    @Test
    void updateSlot_shouldReturnConflictForOverlappingTraining() {

        UUID slotId = UUID.randomUUID();

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                );

        when(trainingService.updateSlot(
                clubId,
                coachId,
                slotId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IllegalStateException(
                        "Coach already has an overlapping individual training slot"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateSlot(
                                slotId,
                                request,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void updateSlot_shouldReturnConflictForBookedSlot() {

        UUID slotId = UUID.randomUUID();

        UpdateIndividualTrainingSlotRequest request =
                new UpdateIndividualTrainingSlotRequest(
                        futureDate,
                        LocalTime.of(14, 0),
                        LocalTime.of(15, 0)
                );

        when(trainingService.updateSlot(
                clubId,
                coachId,
                slotId,
                request.scheduledDate(),
                request.startTime(),
                request.endTime()
        )).thenThrow(
                new IllegalStateException(
                        "Only available training slots can be updated"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.updateSlot(
                                slotId,
                                request,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void cancelBookedSlotByCoach_shouldReturnOkWhenSuccessful() {

        UUID slotId = UUID.randomUUID();

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        futureDate,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0)
                );

        slot.book();
        slot.cancelBooked();

        when(trainingService.cancelBookedSlotByCoach(
                clubId,
                coachId,
                slotId
        )).thenReturn(slot);

        ResponseEntity<IndividualTrainingSlotResponse> response =
                controller.cancelBookedSlotByCoach(
                        slotId,
                        authentication(coachId, "COACH")
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertNotNull(response.getBody());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                response.getBody().status()
        );

        assertEquals(
                coachId,
                response.getBody().coachId()
        );

        verify(trainingService).cancelBookedSlotByCoach(
                clubId,
                coachId,
                slotId
        );
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectPlayerRole() {

        UUID slotId = UUID.randomUUID();

        Authentication playerAuthentication =
                authentication(UUID.randomUUID(), "PLAYER");

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelBookedSlotByCoach(
                                slotId,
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
    void cancelBookedSlotByCoach_shouldRejectAdminRole() {

        UUID slotId = UUID.randomUUID();

        Authentication adminAuthentication =
                authentication(UUID.randomUUID(), "ADMIN");

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelBookedSlotByCoach(
                                slotId,
                                adminAuthentication
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(trainingService);
    }

    @Test
    void cancelBookedSlotByCoach_shouldRejectUnauthenticatedUser() {

        UUID slotId = UUID.randomUUID();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelBookedSlotByCoach(
                                slotId,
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
    void cancelBookedSlotByCoach_shouldReturnNotFoundForMissingSlot() {

        UUID slotId = UUID.randomUUID();

        when(trainingService.cancelBookedSlotByCoach(
                clubId,
                coachId,
                slotId
        )).thenThrow(
                new IndividualTrainingNotFoundException(
                        "Training slot not found"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelBookedSlotByCoach(
                                slotId,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    @Test
    void cancelBookedSlotByCoach_shouldReturnConflictForAvailableSlot() {

        UUID slotId = UUID.randomUUID();

        when(trainingService.cancelBookedSlotByCoach(
                clubId,
                coachId,
                slotId
        )).thenThrow(
                new IllegalStateException(
                        "Only booked training slots can be cancelled by coach"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelBookedSlotByCoach(
                                slotId,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void cancelBookedSlotByCoach_shouldReturnConflictForStartedTraining() {

        UUID slotId = UUID.randomUUID();

        when(trainingService.cancelBookedSlotByCoach(
                clubId,
                coachId,
                slotId
        )).thenThrow(
                new IllegalStateException(
                        "Training slot has already started"
                )
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.cancelBookedSlotByCoach(
                                slotId,
                                authentication(coachId, "COACH")
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

}
