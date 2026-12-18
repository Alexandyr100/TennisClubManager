package com.tennisclub.tennis_club_manager.integration;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/users/me and GET /api/users/me/export, with a real login and a real PostgreSQL. */
class UserProfileIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final String PASSWORD = "Test12345!";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private UUID clubA;
    private UUID clubB;
    private Account me;
    private Account other;
    private UUID slot;

    private record Account(UUID id, String email) {
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
        clubA = insertClub("Club A");
        clubB = insertClub("Club B");
        me = account(clubA, "player");
        other = account(clubA, "player");
        addActivity(account(clubA, "coach"));
    }

    @Test
    void guestGets401() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me/export")).andExpect(status().isUnauthorized());
    }

    @Test
    void profileShowsOwnDataAndOnlyUpcomingActivity() throws Exception {
        String body = body(login(me), "/api/users/me");

        assertTrue(body.contains(me.email()));
        assertTrue(body.contains("\"role\":\"player\""));
        assertTrue(body.contains("Club A"));
        assertTrue(body.contains("MATCH-FUTURE"));
        assertTrue(body.contains("GROUP-FUTURE"));
        assertTrue(body.contains(slot.toString()));

        assertFalse(body.contains("MATCH-PAST"));
        assertFalse(body.contains("GROUP-PAST"));
        assertFalse(body.contains("MATCH-NOT-MINE"));
        assertNoSecrets(body);
    }

    @Test
    void exportHasAllOwnDataAsAFile() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/api/users/me/export").session(login(me)))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        String body = response.getContentAsString();

        assertTrue(response.getHeader("Content-Disposition").startsWith("attachment"));
        assertTrue(body.contains(me.email()));
        assertTrue(body.contains("MATCH-FUTURE"));
        assertTrue(body.contains("MATCH-PAST"));
        assertTrue(body.contains("GROUP-FUTURE"));
        assertTrue(body.contains("GROUP-PAST"));
        assertTrue(body.contains(slot.toString()));

        assertFalse(body.contains("MATCH-NOT-MINE"));
        assertNoSecrets(body);
    }

    @Test
    void playerFromAnotherClubSeesNoneOfIt() throws Exception {
        MockHttpSession outsider = login(account(clubB, "player"));

        for (String path : new String[] {"/api/users/me", "/api/users/me/export"}) {
            String body = body(outsider, path);
            assertTrue(body.contains("Club B"));
            assertFalse(body.contains("MATCH-"));
            assertFalse(body.contains("GROUP-"));
            assertFalse(body.contains(slot.toString()));
            assertFalse(body.contains(me.email()));
        }
    }

    private void assertNoSecrets(String body) {
        assertFalse(body.contains(other.email()), "e-mail of another user");
        assertFalse(body.contains("$2a$"), "password hash");
        assertFalse(body.toLowerCase().contains("password"), "password field");
    }

    /** Matches and trainings of "me": one coming up, one in the past, and a match that is not mine. */
    private void addActivity(Account coach) {
        LocalDate future = LocalDate.now().plusDays(7);
        LocalDate past = LocalDate.now().minusDays(7);

        addMatch(me, other, future, "MATCH-FUTURE", "accepted");
        addMatch(other, me, past, "MATCH-PAST", "completed");
        addMatch(other, null, future, "MATCH-NOT-MINE", "open");

        addGroupTraining(coach, future, "GROUP-FUTURE");
        addGroupTraining(coach, past, "GROUP-PAST");

        slot = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO individual_training_slots
                    (id, club_id, coach_id, scheduled_date, start_time, end_time, status)
                VALUES (?, ?, ?, ?, '10:00', '11:00', 'booked')
                """, slot, clubA, coach.id(), future);
        jdbcTemplate.update("INSERT INTO individual_training_reservations (slot_id, player_id) VALUES (?, ?)",
                slot, me.id());
    }

    private void addMatch(Account creator, Account opponent, LocalDate date, String level, String status) {
        jdbcTemplate.update("""
                INSERT INTO matches (club_id, creator_id, opponent_id, scheduled_date, scheduled_time, level, status)
                VALUES (?, ?, ?, ?, '18:00', ?, CAST(? AS match_status))
                """, clubA, creator.id(), opponent == null ? null : opponent.id(), date, level, status);
    }

    private void addGroupTraining(Account coach, LocalDate date, String level) {
        UUID training = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO group_trainings (id, club_id, coach_id, scheduled_date, start_time, end_time, level)
                VALUES (?, ?, ?, ?, '18:00', '19:00', ?)
                """, training, clubA, coach.id(), date, level);
        jdbcTemplate.update("""
                INSERT INTO group_enrollments (group_training_id, player_id, status)
                VALUES (?, ?, CAST('main' AS enrollment_status))
                """, training, me.id());
    }

    private Account account(UUID clubId, String role) {
        UUID id = insertUser(clubId, role, role);
        jdbcTemplate.update("UPDATE users SET password_hash = ? WHERE id = ?",
                passwordEncoder.encode(PASSWORD), id);
        String email = jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, id);
        return new Account(id, email);
    }

    private MockHttpSession login(Account account) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(account.email(), PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private String body(MockHttpSession session, String path) throws Exception {
        return mvc.perform(get(path).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
