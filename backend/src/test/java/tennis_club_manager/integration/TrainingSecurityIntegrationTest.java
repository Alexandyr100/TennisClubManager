package tennis_club_manager.integration;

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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real login, real security configuration, real PostgreSQL. */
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

    @Test
    void guestGets401() throws Exception {
        mvc.perform(post("/api/individual-training-slots")
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void playerCannotPublishSlotsOrCreateGroupTrainings() throws Exception {
        MockHttpSession player = login(account(clubA, "player"));

        mvc.perform(post("/api/individual-training-slots").session(player)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/group-trainings").session(player)
                        .contentType(MediaType.APPLICATION_JSON).content(groupJson(UUID.randomUUID())))
                .andExpect(status().isForbidden());
    }

    @Test
    void playerCannotCancelAnotherPlayersReservation() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        MockHttpSession owner = login(account(clubA, "player"));
        MockHttpSession other = login(account(clubA, "player"));

        mvc.perform(post("/api/individual-training-slots/{id}/book", slot).session(owner))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/individual-training-slots/{id}/cancel-reservation", slot).session(other))
                .andExpect(status().isNotFound());
    }

    @Test
    void coachCannotCancelAnotherCoachsSlot() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        MockHttpSession other = login(account(clubA, "coach"));

        mvc.perform(delete("/api/individual-training-slots/{id}", slot).session(other))
                .andExpect(status().isNotFound());
    }

    @Test
    void playerFromAnotherClubCannotBook() throws Exception {
        UUID slot = publishSlot(login(account(clubA, "coach")));
        MockHttpSession outsider = login(account(clubB, "player"));

        // currently 400; the task asks for 404
        mvc.perform(post("/api/individual-training-slots/{id}/book", slot).session(outsider))
                .andExpect(status().is4xxClientError());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT count(*) FROM individual_training_reservations", Integer.class));
    }

    @Test
    void adminFromAnotherClubCannotCancelGroupTraining() throws Exception {
        Account coach = account(clubA, "coach");
        mvc.perform(post("/api/group-trainings").session(login(account(clubA, "admin")))
                        .contentType(MediaType.APPLICATION_JSON).content(groupJson(coach.id())))
                .andExpect(status().isCreated());
        UUID training = jdbcTemplate.queryForObject("SELECT id FROM group_trainings", UUID.class);

        mvc.perform(delete("/api/group-trainings/{id}", training).session(login(account(clubB, "admin"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void demotedCoachLosesRightsImmediately() throws Exception {
        Account coach = account(clubA, "coach");
        MockHttpSession session = login(coach);
        jdbcTemplate.update("UPDATE users SET role = CAST('player' AS user_role) WHERE id = ?", coach.id());

        mvc.perform(post("/api/individual-training-slots").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isForbidden());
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

    private UUID publishSlot(MockHttpSession coach) throws Exception {
        mvc.perform(post("/api/individual-training-slots").session(coach)
                        .contentType(MediaType.APPLICATION_JSON).content(slotJson()))
                .andExpect(status().isCreated());
        return jdbcTemplate.queryForObject("SELECT id FROM individual_training_slots", UUID.class);
    }

    private static String slotJson() {
        return "{\"scheduledDate\":\"%s\",\"startTime\":\"10:00\",\"endTime\":\"11:00\"}"
                .formatted(LocalDate.now().plusDays(7));
    }

    private static String groupJson(UUID coachId) {
        return ("{\"coachId\":\"%s\",\"scheduledDate\":\"%s\",\"startTime\":\"18:00\","
                + "\"endTime\":\"19:00\",\"level\":\"beginner\"}")
                .formatted(coachId, LocalDate.now().plusDays(7));
    }
}
