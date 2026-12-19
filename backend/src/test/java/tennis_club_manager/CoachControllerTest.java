package tennis_club_manager;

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

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoachControllerTest {

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private CoachController controller;

    private final UUID clubId = UUID.randomUUID();

    private Authentication authentication(
            String role,
            UUID authenticatedClubId
    ) {
        TrainingPrincipal principal = new TrainingPrincipal() {

            @Override
            public UUID getUserId() {
                return UUID.randomUUID();
            }

            @Override
            public UUID getClubId() {
                return authenticatedClubId;
            }
        };

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority(role))
        );
    }

    private User createCoach(
            String firstName,
            String lastName
    ) {
        return User.builder()
                .id(UUID.randomUUID())
                .firstName(firstName)
                .lastName(lastName)
                .role(Role.coach)
                .build();
    }

    @Test
    void shouldReturnCoachesFromAuthenticatedClub() {

        User first = createCoach("Ivan", "Petrov");
        User second = createCoach("Maria", "Ivanova");

        when(userRepo
                .findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
                        clubId,
                        Role.coach
                ))
                .thenReturn(List.of(second, first));

        ResponseEntity<List<CoachResponse>> response =
                controller.getCoaches(
                        authentication("ROLE_PLAYER", clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(2, response.getBody().size());

        assertEquals(
                "Maria",
                response.getBody().getFirst().firstName()
        );

        assertEquals(
                "Ivanova",
                response.getBody().getFirst().lastName()
        );

        verify(userRepo)
                .findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
                        clubId,
                        Role.coach
                );
    }

    @Test
    void shouldReturnEmptyListWhenNoCoachesExist() {

        when(userRepo
                .findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
                        clubId,
                        Role.coach
                ))
                .thenReturn(List.of());

        ResponseEntity<List<CoachResponse>> response =
                controller.getCoaches(
                        authentication("ROLE_PLAYER", clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
    }

    @Test
    void shouldAllowCoachToViewCoaches() {

        when(userRepo
                .findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
                        clubId,
                        Role.coach
                ))
                .thenReturn(List.of());

        ResponseEntity<List<CoachResponse>> response =
                controller.getCoaches(
                        authentication("ROLE_COACH", clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void shouldAllowAdminToViewCoaches() {

        when(userRepo
                .findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
                        clubId,
                        Role.coach
                ))
                .thenReturn(List.of());

        ResponseEntity<List<CoachResponse>> response =
                controller.getCoaches(
                        authentication("ROLE_ADMIN", clubId)
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void shouldRejectUnauthenticatedRequest() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getCoaches(null)
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(userRepo);
    }

    @Test
    void shouldRejectInvalidRole() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getCoaches(
                                authentication("ROLE_GUEST", clubId)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(userRepo);
    }

    @Test
    void shouldRejectMissingClubContext() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> controller.getCoaches(
                                authentication("ROLE_PLAYER", null)
                        )
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(userRepo);
    }
}
