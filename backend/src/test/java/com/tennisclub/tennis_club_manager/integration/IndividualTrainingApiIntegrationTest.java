package com.tennisclub.tennis_club_manager.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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

class IndividualTrainingApiIntegrationTest extends AbstractPostgresIntegrationTest {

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
    private MockHttpSession coach;
    private MockHttpSession player;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
        UUID club = insertClub("Club A");
        coachId = insertNamedUser(club, "coach", "Георги", "Николов");
        coach = login(coachId);
        player = login(insertNamedUser(club, "player", "Петър", "Иванов"));
    }

    @Test
    void slotsCarryCoachAndPlayerNamesAndTheCoachSeesOwnSchedule() throws Exception {
        LocalDate date = LocalDate.now().plusDays(3);
        String created = mvc.perform(post("/api/individual-trainings/slots").session(coach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledDate\":\"%s\",\"startTime\":\"10:00\",\"endTime\":\"11:00\"}".formatted(date)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coachName").value("Георги Николов"))
                .andExpect(jsonPath("$.playerName").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String slotId = JsonPath.read(created, "$.id");

        mvc.perform(get("/api/individual-trainings").param("date", date.toString()).session(player))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(slotId))
                .andExpect(jsonPath("$[0].coachName").value("Георги Николов"));

        mvc.perform(post("/api/individual-trainings/{id}/book", slotId).session(player))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerName").value("Петър Иванов"));

        mvc.perform(get("/api/individual-trainings/mine").session(coach))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(slotId))
                .andExpect(jsonPath("$[0].status").value("booked"))
                .andExpect(jsonPath("$[0].playerName").value("Петър Иванов"));

        mvc.perform(get("/api/individual-trainings/mine").session(player))
                .andExpect(status().isForbidden());
    }

    @Test
    void removingAFreeSlotQueuesAnEmailForTheCoachOnly() throws Exception {
        LocalDate date = LocalDate.now().plusDays(3);
        String created = mvc.perform(post("/api/individual-trainings/slots").session(coach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scheduledDate\":\"%s\",\"startTime\":\"12:00\",\"endTime\":\"13:00\"}".formatted(date)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String slotId = JsonPath.read(created, "$.id");

        mvc.perform(delete("/api/individual-trainings/{id}", slotId).session(coach))
                .andExpect(status().isOk());

        List<Map<String, Object>> emails = jdbcTemplate.queryForList(
                "SELECT user_id, event_type, payload FROM email_notifications");
        assertEquals(1, emails.size());
        assertEquals("INDIVIDUAL_SLOT_REMOVED", emails.get(0).get("event_type"));
        assertEquals(coachId, emails.get(0).get("user_id"));
        assertTrue(emails.get(0).get("payload").toString().contains("12:00"));
    }

    private UUID insertNamedUser(UUID clubId, String role, String firstName, String lastName) {
        UUID id = insertUser(clubId, role, role);
        jdbcTemplate.update("UPDATE users SET first_name = ?, last_name = ? WHERE id = ?", firstName, lastName, id);
        return id;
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
