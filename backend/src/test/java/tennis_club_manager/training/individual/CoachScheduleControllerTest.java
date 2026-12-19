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
class CoachScheduleControllerTest {

    @Mock
    private CoachScheduleService coachScheduleService;

    @InjectMocks
    private CoachScheduleController controller;

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();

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

    private CoachScheduleResponse sampleSlot() {
        return new CoachScheduleResponse(
                UUID.randomUUID(),
                LocalDate.now().plusDays(3),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                IndividualTrainingSlot.SlotStatus.available,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    @Test
    void shouldReturnCoachSchedule() {

        CoachScheduleResponse slot = sampleSlot();

        when(coachScheduleService.getMySchedule(clubId, coachId))
                .thenReturn(List.of(slot));

        ResponseEntity<List<CoachScheduleResponse>> response =
                controller.getMySchedule(
                        authentication("ROLE_COACH", coachId, clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals(slot, response.getBody().getFirst());

        verify(coachScheduleService)
                .getMySchedule(clubId, coachId);
    }

    @Test
    void shouldReturnEmptySchedule() {

        when(coachScheduleService.getMySchedule(clubId, coachId))
                .thenReturn(List.of());

        ResponseEntity<List<CoachScheduleResponse>> response =
                controller.getMySchedule(
                        authentication("ROLE_COACH", coachId, clubId)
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
                        () -> controller.getMySchedule(null)
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(coachScheduleService);
    }

    @Test
    void shouldRejectPlayerAccess() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMySchedule(
                                authentication("ROLE_PLAYER", coachId, clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(coachScheduleService);
    }

    @Test
    void shouldRejectAdminAccess() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMySchedule(
                                authentication("ROLE_ADMIN", coachId, clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(coachScheduleService);
    }

    @Test
    void shouldRejectInvalidPrincipal() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "invalid-user",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_COACH")
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMySchedule(authentication)
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(coachScheduleService);
    }

    @Test
    void shouldRejectMissingClubContext() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMySchedule(
                                authentication("ROLE_COACH", coachId, null)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(coachScheduleService);
    }

    @Test
    void shouldRejectMissingCoachId() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getMySchedule(
                                authentication("ROLE_COACH", null, clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(coachScheduleService);
    }
}
