package com.tennisclub.tennis_club_manager.integration;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GroupTrainingApiIntegrationTest
        extends AbstractPostgresIntegrationTest {

    private static final String PASSWORD = "Test12345!";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilter;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private UUID coachId;
    private MockHttpSession admin;

    private final List<UUID> playerIds = new ArrayList<>();
    private final List<MockHttpSession> players = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(securityFilter)
                .build();

        playerIds.clear();
        players.clear();

        UUID clubId = insertClub("Integration Test Club");

        coachId = insertUser(clubId, "coach", "coach");
        UUID adminId = insertUser(clubId, "admin", "admin");

        admin = login(adminId);

        for (int i = 0; i < 6; i++) {
            UUID playerId = insertUser(
                    clubId, "player", "player-" + i
            );

            playerIds.add(playerId);
            players.add(login(playerId));
        }
    }

    @Test
    void enrollmentCancellationPromotesReserveAndQueuesNotifications()
            throws Exception {

        LocalDate date = LocalDate.now().plusDays(5);

        String request = """
                {
                  "coachId": "%s",
                  "scheduledDate": "%s",
                  "startTime": "10:00",
                  "endTime": "11:00",
                  "level": "beginner"
                }
                """.formatted(coachId, date);

        String response = mvc.perform(
                        post("/api/group-trainings")
                                .session(admin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String trainingId = JsonPath.read(response, "$.id");

        for (int i = 0; i < 4; i++) {
            mvc.perform(
                            post("/api/group-trainings/{id}/enroll",
                                    trainingId)
                                    .session(players.get(i))
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("main"));
        }

        for (int i = 4; i < 6; i++) {
            mvc.perform(
                            post("/api/group-trainings/{id}/enroll",
                                    trainingId)
                                    .session(players.get(i))
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("reserve"))
                    .andExpect(jsonPath("$.queuePosition")
                            .value(i - 3));
        }

        mvc.perform(
                        get("/api/group-trainings/{id}/participants",
                                trainingId)
                                .session(admin)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainPlayers.length()").value(4))
                .andExpect(jsonPath("$.reserves.length()").value(2))
                .andExpect(jsonPath("$.freeMainSlots").value(0))
                .andExpect(jsonPath("$.freeReserveSlots").value(2));

        mvc.perform(
                        post("/api/group-trainings/{id}/cancel-enrollment",
                                trainingId)
                                .session(players.getFirst())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));

        mvc.perform(
                        get("/api/group-trainings/{id}/participants",
                                trainingId)
                                .session(admin)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainPlayers.length()").value(4))
                .andExpect(jsonPath("$.reserves.length()").value(1))
                .andExpect(jsonPath("$.reserves[0].queuePosition").value(1));

        UUID promotedPlayerId = playerIds.get(4);
        UUID remainingReserveId = playerIds.get(5);

        assertEquals("main", enrollmentStatus(
                trainingId, promotedPlayerId
        ));

        assertEquals("reserve", enrollmentStatus(
                trainingId, remainingReserveId
        ));

        assertEquals("cancelled", enrollmentStatus(
                trainingId, playerIds.getFirst()
        ));

        assertEquals(8, countNotifications("GROUP_ENROLLED_MAIN"));
        assertEquals(2, countNotifications("GROUP_ENROLLED_RESERVE"));
        assertEquals(2, countNotifications("GROUP_ENROLLMENT_CANCELLED"));
        assertEquals(2, countNotifications("RESERVE_PROMOTED"));

        assertEquals(1, countReservePromotedNotificationsForRecipient(
                promotedPlayerId
        ));

        assertEquals(1, countReservePromotedNotificationsForRecipient(
                coachId
        ));
    }

    private String enrollmentStatus(
            String trainingId, UUID playerId
    ) {
        return jdbcTemplate.queryForObject(
                """
                SELECT status::text
                FROM group_enrollments
                WHERE group_training_id = ?
                  AND player_id = ?
                """,
                String.class,
                UUID.fromString(trainingId),
                playerId
        );
    }

    private int countNotifications(String eventType) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM email_notifications
                WHERE event_type = ?
                """,
                Integer.class,
                eventType
        );

        if (count == null) {
            throw new IllegalStateException(
                    "Notification count query returned null"
            );
        }

        return count;
    }

    private int countReservePromotedNotificationsForRecipient(
            UUID recipientId
    ) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT count(*)
                FROM email_notifications
                WHERE event_type = ?
                  AND user_id = ?
                """,
                Integer.class,
                "RESERVE_PROMOTED",
                recipientId
        );

        if (count == null) {
            throw new IllegalStateException(
                    "Recipient notification count returned null"
            );
        }

        return count;
    }

    private MockHttpSession login(UUID userId) throws Exception {
        jdbcTemplate.update(
                "UPDATE users SET password_hash = ? WHERE id = ?",
                passwordEncoder.encode(PASSWORD),
                userId
        );

        String email = jdbcTemplate.queryForObject(
                "SELECT email FROM users WHERE id = ?",
                String.class,
                userId
        );

        return (MockHttpSession) mvc.perform(
                        post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "email": "%s",
                                          "password": "%s"
                                        }
                                        """.formatted(email, PASSWORD))
                )
                .andExpect(status().isOk())
                .andReturn()
                .getRequest()
                .getSession(false);
    }
}
