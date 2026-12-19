package com.tennisclub.tennis_club_manager.club;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.tennisclub.tennis_club_manager.match.CurrentSessionUserProvider;

class ClubControllerTest {

    private ClubService clubService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        clubService = mock(ClubService.class);
        ClubController controller = new ClubController(clubService, new CurrentSessionUserProvider());
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void listClubsReturnsPublicClubList() throws Exception {
        UUID id = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(clubService.getAllClubs()).thenReturn(List.of(
                new ClubDto(id, "ТК София", "бул. България 10, София", 42.6712, 23.2981)
        ));

        mockMvc.perform(get("/api/clubs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].name").value("ТК София"))
                .andExpect(jsonPath("$[0].latitude").value(42.6712))
                .andExpect(jsonPath("$[0].longitude").value(23.2981));
    }

    @Test
    void updateClubLocationAllowsAdminSession() throws Exception {
        UUID clubId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID adminId = UUID.fromString("10000000-0000-0000-0000-000000000001");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", adminId);
        session.setAttribute("clubId", clubId);
        session.setAttribute("role", "admin");

        when(clubService.updateClubLocation(clubId, "admin", "бул. Витоша 1, София", null, null))
                .thenReturn(new ClubDto(clubId, "ТК София", "бул. Витоша 1, София", 42.6977, 23.3219));

        mockMvc.perform(put("/api/admin/club/location")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"бул. Витоша 1, София\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value("бул. Витоша 1, София"))
                .andExpect(jsonPath("$.latitude").value(42.6977))
                .andExpect(jsonPath("$.longitude").value(23.3219));
    }

    @Test
    void updateClubLocationReturns401WithoutSession() throws Exception {
        mockMvc.perform(put("/api/admin/club/location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"address\":\"бул. Витоша 1, София\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").exists());
    }
}
