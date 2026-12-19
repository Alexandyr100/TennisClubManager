package com.tennisclub.tennis_club_manager.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

class MatchApiIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final String PASSWORD = "Test12345!";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private UUID creatorId;
    private UUID opponentId;
    private MockHttpSession creator;
    private MockHttpSession opponent;
    private MockHttpSession admin;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
        UUID club = insertClub("Club A");
        creatorId = insertUser(club, "player", "creator");
        opponentId = insertUser(club, "player", "opponent");
        UUID adminId = insertUser(club, "admin", "admin");
        creator = login(creatorId);
        opponent = login(opponentId);
        admin = login(adminId);
    }

    @Test
    void matchGoesFromInvitationToConfirmedResultThroughTheDocumentedAddresses() throws Exception {
        LocalDate date = LocalDate.now().plusDays(7);
        String created = mvc.perform(post("/api/matches").session(creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledDate\":\"%s\",\"scheduledTime\":\"18:00\",\"level\":\"Средно\"}".formatted(date)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("open"))
                .andReturn().getResponse().getContentAsString();
        String matchId = JsonPath.read(created, "$.id");

        mvc.perform(post("/api/matches/{id}/accept", matchId).session(creator))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/matches/{id}/accept", matchId).session(opponent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("accepted"));

        mvc.perform(patch("/api/matches/{id}", matchId).session(creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledDate\":\"%s\",\"scheduledTime\":\"19:00\"}".formatted(date.plusDays(1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduledDate").value(date.plusDays(1).toString()));

        mvc.perform(post("/api/matches/{id}/result", matchId).session(opponent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"winnerId\":\"%s\",\"score\":\"6-4, 6-2\"}".formatted(creatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("pending_confirmation"));
        assertEquals(1000, elo(creatorId));
        assertEquals(1000, elo(opponentId));

        mvc.perform(post("/api/matches/{id}/confirm-result", matchId).session(opponent))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/matches/{id}/confirm-result", matchId).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"));
        assertEquals(1016, elo(creatorId));
        assertEquals(984, elo(opponentId));

        mvc.perform(post("/api/matches/{id}/confirm-result", matchId).session(admin))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/matches/{id}", matchId).session(creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledDate\":\"%s\",\"scheduledTime\":\"10:00\"}".formatted(date.plusDays(2))))
                .andExpect(status().isConflict());
        assertEquals(1016, elo(creatorId));

        Integer updates = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM email_notifications WHERE event_type = 'MATCH_UPDATED'", Integer.class);
        assertEquals(2, updates);
    }

    private int elo(UUID userId) {
        return jdbcTemplate.queryForObject("SELECT elo_rating FROM users WHERE id = ?", Integer.class, userId);
    }

    private MockHttpSession login(UUID userId) throws Exception {
        jdbcTemplate.update("UPDATE users SET password_hash = ? WHERE id = ?", passwordEncoder.encode(PASSWORD), userId);
        String email = jdbcTemplate.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }
}
