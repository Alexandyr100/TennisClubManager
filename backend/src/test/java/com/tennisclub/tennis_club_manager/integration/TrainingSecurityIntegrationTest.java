package com.tennisclub.tennis_club_manager.integration;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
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
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrainingSecurityIntegrationTest extends AbstractPostgresIntegrationTest {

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

    private record Account(UUID id, String email) {
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
        clubA = insertClub("Club A");
        clubB = insertClub("Club B");
    }

    // ---------- roles and login ----------

    @Test
    void guestGets401() throws Exception {
        mvc.perform(post("/api/individual-trainings/slots")
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/individual-trainings").param("date", LocalDate.now().plusDays(7).toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordGets401() throws Exception {
        Account player = account(clubA, "player");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(player.email())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sessionWithoutLoginGets401() throws Exception {
        mvc.perform(get("/api/group-trainings").param("date", date()).session(new MockHttpSession()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void playerCannotPublishSlotsOrCreateGroupTrainings() throws Exception {
        MockHttpSession player = login(account(clubA, "player"));

        mvc.perform(post("/api/individual-trainings/slots").session(player)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/group-trainings").session(player)
                        .contentType(MediaType.APPLICATION_JSON).content(groupJson(UUID.randomUUID())))
                .andExpect(status().isForbidden());
    }

    // ---------- acting in someone else's name ----------

    @Test
    void playerCannotEnrollSomeoneElseByPuttingTheirIdInTheBody() throws Exception {
        UUID training = createGroupTraining(account(clubA, "coach"));
        Account me = account(clubA, "player");
        Account other = account(clubA, "player");

        mvc.perform(post("/api/group-trainings/{id}/enroll", training).session(login(me))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":\"%s\"}".formatted(other.id())))
                .andExpect(status().isOk());

        assertEquals(List.of(me.id()),
                jdbcTemplate.queryForList("SELECT player_id FROM group_enrollments", UUID.class));
    }

    @Test
    void playerCannotBookForSomeoneElseByPuttingTheirIdInTheBody() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        Account me = account(clubA, "player");
        Account other = account(clubA, "player");

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(login(me))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":\"%s\"}".formatted(other.id())))
                .andExpect(status().isOk());

        assertEquals(List.of(me.id()),
                jdbcTemplate.queryForList(
                        "SELECT player_id FROM individual_trainings WHERE player_id IS NOT NULL", UUID.class));
    }

    @Test
    void coachCannotPublishSlotInAnotherCoachsName() throws Exception {
        Account me = account(clubA, "coach");
        Account other = account(clubA, "coach");

        mvc.perform(post("/api/individual-trainings/slots").session(login(me))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coachId\":\"%s\",\"scheduledDate\":\"%s\",\"startTime\":\"10:00\",\"endTime\":\"11:00\"}"
                                .formatted(other.id(), date())))
                .andExpect(status().isCreated());

        assertEquals(List.of(me.id()),
                jdbcTemplate.queryForList("SELECT coach_id FROM individual_trainings", UUID.class));
    }

    @Test
    void coachPublishesAvailableSlotWithoutPlayer() throws Exception {
        MockHttpSession coach = login(account(clubA, "coach"));

        mvc.perform(post("/api/individual-trainings/slots").session(coach)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("available"))
                .andExpect(jsonPath("$.playerId").doesNotExist());

        mvc.perform(post("/api/individual-trainings/slots").session(coach)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isConflict());
    }

    @Test
    void playerBooksSlotAndBothSidesAreNotified() throws Exception {
        Account coach = account(clubA, "coach");
        Account player = account(clubA, "player");
        UUID slot = publishSlot(login(coach));

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(login(player)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("booked"))
                .andExpect(jsonPath("$.playerId").value(player.id().toString()));

        assertEquals(player.id(), jdbcTemplate.queryForObject(
                "SELECT player_id FROM individual_trainings WHERE id = ?", UUID.class, slot));
        assertEquals(1, notificationsFor(player.id(), "INDIVIDUAL_BOOKED"));
        assertEquals(1, notificationsFor(coach.id(), "INDIVIDUAL_BOOKED"));

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(login(account(clubA, "player"))))
                .andExpect(status().isConflict());
    }

    // ---------- other people's reservations, slots and trainings ----------

    @Test
    void playerCannotCancelAnotherPlayersBooking() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        MockHttpSession owner = login(account(clubA, "player"));
        MockHttpSession other = login(account(clubA, "player"));

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(owner))
                .andExpect(status().isOk());
        mvc.perform(post("/api/individual-trainings/{id}/cancel", slot).session(other))
                .andExpect(status().isNotFound());
        assertEquals("booked", statusOf(slot));
    }

    @Test
    void playerCancelsOwnBookingAndSlotBecomesAvailable() throws Exception {
        Account coach = account(clubA, "coach");
        Account player = account(clubA, "player");
        UUID slot = publishSlot(login(coach));
        MockHttpSession session = login(player);

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(session))
                .andExpect(status().isOk());
        mvc.perform(post("/api/individual-trainings/{id}/cancel", slot).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("available"))
                .andExpect(jsonPath("$.playerId").doesNotExist());

        assertEquals("available", statusOf(slot));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT player_id FROM individual_trainings WHERE id = ?", UUID.class, slot));
        assertEquals(1, notificationsFor(player.id(), "INDIVIDUAL_CANCELLED"));
        assertEquals(1, notificationsFor(coach.id(), "INDIVIDUAL_CANCELLED"));

        mvc.perform(post("/api/individual-trainings/{id}/cancel", slot).session(session))
                .andExpect(status().isConflict());
        assertEquals(1, notificationsFor(player.id(), "INDIVIDUAL_CANCELLED"));
    }

    @Test
    void coachOfSlotCancelsBookingButAnotherCoachCannot() throws Exception {
        Account coach = account(clubA, "coach");
        Account player = account(clubA, "player");
        MockHttpSession coachSession = login(coach);
        UUID slot = publishSlot(coachSession);

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(login(player)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/individual-trainings/{id}/cancel", slot).session(login(account(clubA, "coach"))))
                .andExpect(status().isNotFound());
        assertEquals("booked", statusOf(slot));

        mvc.perform(post("/api/individual-trainings/{id}/cancel", slot).session(coachSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("available"));

        assertEquals("available", statusOf(slot));
        assertEquals(1, notificationsFor(player.id(), "INDIVIDUAL_CANCELLED"));
        assertEquals(1, notificationsFor(coach.id(), "INDIVIDUAL_CANCELLED"));
    }

    @Test
    void coachEditsOnlyOwnAvailableSlot() throws Exception {
        MockHttpSession coach = login(account(clubA, "coach"));
        UUID slot = publishSlot(coach);
        String newTime = "{\"scheduledDate\":\"%s\",\"startTime\":\"12:00\",\"endTime\":\"13:30\"}"
                .formatted(LocalDate.now().plusDays(8));

        mvc.perform(put("/api/individual-trainings/{id}", slot).session(login(account(clubA, "coach")))
                        .contentType(MediaType.APPLICATION_JSON).content(newTime))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/individual-trainings/{id}", slot).session(login(account(clubA, "player")))
                        .contentType(MediaType.APPLICATION_JSON).content(newTime))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/individual-trainings/{id}", slot).session(coach)
                        .contentType(MediaType.APPLICATION_JSON).content(newTime))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value(startsWith("12:00")))
                .andExpect(jsonPath("$.status").value("available"));

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(login(account(clubA, "player"))))
                .andExpect(status().isOk());

        mvc.perform(put("/api/individual-trainings/{id}", slot).session(coach)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/individual-trainings/{id}", slot).session(coach))
                .andExpect(status().isConflict());
        assertEquals("booked", statusOf(slot));
    }

    @Test
    void coachCannotCancelAnotherCoachsSlot() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        MockHttpSession other = login(account(clubA, "coach"));

        mvc.perform(delete("/api/individual-trainings/{id}", slot).session(other))
                .andExpect(status().isNotFound());
        assertEquals("available", statusOf(slot));
    }

    @Test
    void coachSoftDeletesOwnAvailableSlot() throws Exception {
        MockHttpSession coach = login(account(clubA, "coach"));
        UUID slot = publishSlot(coach);

        mvc.perform(delete("/api/individual-trainings/{id}", slot).session(coach))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));

        assertEquals("cancelled", statusOf(slot));
        mvc.perform(get("/api/individual-trainings").session(coach)
                        .param("date", LocalDate.now().plusDays(7).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void coachCannotEditAnotherCoachsGroupTraining() throws Exception {
        Account owner = account(clubA, "coach");
        UUID training = createGroupTraining(owner);

        mvc.perform(put("/api/group-trainings/{id}", training).session(login(account(clubA, "coach")))
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson(owner.id())))
                .andExpect(status().isForbidden());

        assertEquals("beginner", level(training));
    }

    @Test
    void coachCannotCancelAnotherCoachsGroupTraining() throws Exception {
        UUID training = createGroupTraining(account(clubA, "coach"));

        mvc.perform(delete("/api/group-trainings/{id}", training).session(login(account(clubA, "coach"))))
                .andExpect(status().is4xxClientError());

        assertEquals("scheduled", jdbcTemplate.queryForObject(
                "SELECT status::text FROM group_trainings WHERE id = ?", String.class, training));
    }

    // ---------- other clubs ----------

    @Test
    void playerFromAnotherClubCannotSeeOrBook() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        MockHttpSession outsider = login(account(clubB, "player"));

        mvc.perform(get("/api/individual-trainings").session(outsider)
                        .param("date", LocalDate.now().plusDays(7).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(outsider))
                .andExpect(status().isNotFound());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM individual_trainings WHERE player_id IS NOT NULL", Integer.class));
    }

    @Test
    void coachFromAnotherClubCannotEditGroupTraining() throws Exception {
        Account owner = account(clubA, "coach");
        UUID training = createGroupTraining(owner);

        mvc.perform(put("/api/group-trainings/{id}", training).session(login(account(clubB, "coach")))
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson(owner.id())))
                .andExpect(status().is4xxClientError());

        assertEquals("beginner", level(training));
    }

    @Test
    void adminFromAnotherClubCannotCancelGroupTraining() throws Exception {
        UUID training = createGroupTraining(account(clubA, "coach"));

        mvc.perform(delete("/api/group-trainings/{id}", training).session(login(account(clubB, "admin"))))
                .andExpect(status().isNotFound());
    }

    // ---------- membership is checked on every request ----------

    @Test
    void demotedCoachLosesRightsImmediately() throws Exception {
        Account coach = account(clubA, "coach");
        MockHttpSession session = login(coach);
        jdbcTemplate.update("UPDATE users SET role = CAST('player' AS user_role) WHERE id = ?", coach.id());

        mvc.perform(post("/api/individual-trainings/slots").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isForbidden());
    }

    @Test
    void playerFromAnotherClubDoesNotSeeTheTrainings() throws Exception {
        publishSlot(login(account(clubA, "coach")));
        UUID training = createGroupTraining(account(clubA, "coach"));
        MockHttpSession insider = login(account(clubA, "player"));
        MockHttpSession outsider = login(account(clubB, "player"));

        assertNotEquals("[]", list(insider, "/api/individual-trainings"));
        assertNotEquals("[]", list(insider, "/api/group-trainings"));
        assertEquals("[]", list(outsider, "/api/individual-trainings"));
        assertEquals("[]", list(outsider, "/api/group-trainings"));

        mvc.perform(get("/api/group-trainings/{id}/participants", training).session(outsider))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletedUserLosesAccessImmediately() throws Exception {
        Account player = account(clubA, "player");
        MockHttpSession session = login(player);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", player.id());

        mvc.perform(get("/api/group-trainings").param("date", date()).session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void playerMovedToAnotherClubLosesAccessToTheOldClub() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        Account player = account(clubA, "player");
        MockHttpSession session = login(player);
        jdbcTemplate.update("UPDATE users SET club_id = ? WHERE id = ?", clubB, player.id());

        mvc.perform(post("/api/individual-trainings/{id}/book", slot).session(session))
                .andExpect(status().is4xxClientError());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM individual_trainings WHERE player_id IS NOT NULL", Integer.class));
    }

    // ---------- known gaps in the training modules (enable when fixed) ----------

    @Test
    void bookingASlotInAnotherClubShouldReturn404() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));

        mvc.perform(post("/api/individual-trainings/{id}/book", slot)
                        .session(login(account(clubB, "player"))))
                .andExpect(status().isNotFound());
    }

    @Disabled("Fails until enrolling in a training that is not found answers 404 instead of 400")
    @Test
    void enrollingInAnotherClubsTrainingShouldReturn404() throws Exception {
        UUID training = createGroupTraining(account(clubA, "coach"));

        mvc.perform(post("/api/group-trainings/{id}/enroll", training)
                        .session(login(account(clubB, "player"))))
                .andExpect(status().isNotFound());
    }

    @Disabled("Fails until GroupTrainingService checks that coachId is a coach of the same club")
    @Test
    void adminCannotAssignACoachFromAnotherClub() throws Exception {
        Account foreignCoach = account(clubB, "coach");

        mvc.perform(post("/api/group-trainings").session(login(account(clubA, "admin")))
                        .contentType(MediaType.APPLICATION_JSON).content(groupJson(foreignCoach.id())))
                .andExpect(status().is4xxClientError());
        assertEquals(0, jdbcTemplate.queryForObject("SELECT count(*) FROM group_trainings", Integer.class));
    }

    // ---------- helpers ----------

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

    private UUID publishSlot(MockHttpSession coach) throws Exception {
        mvc.perform(post("/api/individual-trainings/slots").session(coach)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isCreated());
        return jdbcTemplate.queryForObject("SELECT id FROM individual_trainings", UUID.class);
    }

    /** A club A admin creates a group training led by the given coach. */
    private UUID createGroupTraining(Account coach) throws Exception {
        mvc.perform(post("/api/group-trainings").session(login(account(clubA, "admin")))
                        .contentType(MediaType.APPLICATION_JSON).content(groupJson(coach.id())))
                .andExpect(status().isCreated());
        return jdbcTemplate.queryForObject(
                "SELECT id FROM group_trainings WHERE coach_id = ?", UUID.class, coach.id());
    }

    private String list(MockHttpSession session, String path) throws Exception {
        return mvc.perform(get(path).param("date", date()).session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String level(UUID training) {
        return jdbcTemplate.queryForObject("SELECT level FROM group_trainings WHERE id = ?", String.class, training);
    }

    private String statusOf(UUID slot) {
        return jdbcTemplate.queryForObject(
                "SELECT status::text FROM individual_trainings WHERE id = ?", String.class, slot);
    }

    private int notificationsFor(UUID userId, String eventType) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM email_notifications WHERE user_id = ? AND event_type = ?",
                Integer.class, userId, eventType);
    }

    private static String date() {
        return LocalDate.now().plusDays(7).toString();
    }

    private static String slotJson() {
        return "{\"scheduledDate\":\"%s\",\"startTime\":\"10:00\",\"endTime\":\"11:00\"}".formatted(date());
    }

    private static String groupJson(UUID coachId) {
        return ("{\"coachId\":\"%s\",\"scheduledDate\":\"%s\",\"startTime\":\"18:00\","
                + "\"endTime\":\"19:00\",\"level\":\"beginner\"}").formatted(coachId, date());
    }

    private static String updateJson(UUID coachId) {
        return ("{\"coachId\":\"%s\",\"scheduledDate\":\"%s\",\"startTime\":\"18:00\","
                + "\"endTime\":\"19:00\",\"level\":\"advanced\"}").formatted(coachId, date());
    }
}
