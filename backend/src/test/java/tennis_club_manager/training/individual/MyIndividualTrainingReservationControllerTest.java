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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MyIndividualTrainingReservationControllerTest {

    @Mock
    private MyIndividualTrainingReservationService reservationService;

    @InjectMocks
    private MyIndividualTrainingReservationController controller;

    private final UUID clubId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    private Authentication authentication(
            String role,
            UUID userId,
            UUID userClubId
    ) {
        TrainingPrincipal principal = new TrainingPrincipal() {

            @Override
            public UUID getUserId() {
                return userId;
            }

            @Override
            public UUID getClubId() {
                return userClubId;
            }
        };

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority(role))
        );
    }

    private MyIndividualTrainingReservationResponse sampleReservation() {
        return new MyIndividualTrainingReservationResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Ivan",
                "Petrov",
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                IndividualTrainingReservation.ReservationStatus.booked,
                LocalDateTime.now(),
                null
        );
    }

    @Test
    void shouldReturnPlayerReservations() {

        MyIndividualTrainingReservationResponse reservation =
                sampleReservation();

        when(reservationService.getMyReservations(clubId, playerId))
                .thenReturn(List.of(reservation));

        ResponseEntity<List<MyIndividualTrainingReservationResponse>> response =
                controller.getMyReservations(
                        authentication("ROLE_PLAYER", playerId, clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals(reservation, response.getBody().getFirst());

        verify(reservationService)
                .getMyReservations(clubId, playerId);
    }

    @Test
    void shouldReturnEmptyListWhenPlayerHasNoReservations() {

        when(reservationService.getMyReservations(clubId, playerId))
                .thenReturn(List.of());

        ResponseEntity<List<MyIndividualTrainingReservationResponse>> response =
                controller.getMyReservations(
                        authentication("ROLE_PLAYER", playerId, clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test
    void shouldRejectUnauthenticatedRequest() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMyReservations(null)
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldRejectCoachAccess() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMyReservations(
                                authentication("ROLE_COACH", playerId, clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldRejectAdminAccess() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMyReservations(
                                authentication("ROLE_ADMIN", playerId, clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldRejectMissingClubContext() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMyReservations(
                                authentication("ROLE_PLAYER", playerId, null)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldRejectMissingUserId() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMyReservations(
                                authentication("ROLE_PLAYER", null, clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldRejectInvalidPrincipal() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "invalid-user",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_PLAYER")
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMyReservations(authentication)
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(reservationService);
    }
}
