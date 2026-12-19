package com.tickethub.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.tickethub.config.SecurityConfig;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TicketDeleteTest {

    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";
    private static final String SOFIA_ID = "691a48d3-1b4b-404d-8779-0eab784d4c5b";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void deletedTicketDisappearsFromListsAndStatsButStaysInDatabase() throws Exception {
        Long id = ticketId("Demande de second écran");
        Long supportId = teamId("Support");

        mockMvc.perform(delete("/api/tickets/" + id).with(token(KARIM_ID, "agent", "tickets.delete")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tickets/" + id).with(token(KARIM_ID, "agent")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tickets").with(token(KARIM_ID, "agent")))
                .andExpect(jsonPath("$.page.totalElements").value(19));
        mockMvc.perform(get("/api/teams/" + supportId).with(token(LINA_ID, "team_admin")))
                .andExpect(jsonPath("$.ticketsByStatus.OPEN").value(7));

        Integer rows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM tickets WHERE id = ? AND deleted_at IS NOT NULL", Integer.class, id);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void agentWithoutPermissionCannotDelete() throws Exception {
        Long id = ticketId("Wi-Fi instable en salle de réunion");
        mockMvc.perform(delete("/api/tickets/" + id).with(token(SOFIA_ID, "agent")))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentCannotDeleteTicketOfAnotherTeam() throws Exception {
        Long id = ticketId("Demande de second écran");
        mockMvc.perform(delete("/api/tickets/" + id).with(token(SOFIA_ID, "agent", "tickets.delete")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teamAdminCanDelete() throws Exception {
        Long id = ticketId("Demande de second écran");
        mockMvc.perform(delete("/api/tickets/" + id).with(token(LINA_ID, "team_admin", "tickets.delete")))
                .andExpect(status().isNoContent());
    }

    @Test
    void deletingTwiceReturns404() throws Exception {
        Long id = ticketId("Demande de second écran");
        mockMvc.perform(delete("/api/tickets/" + id).with(token(KARIM_ID, "agent", "tickets.delete")))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/tickets/" + id).with(token(KARIM_ID, "agent", "tickets.delete")))
                .andExpect(status().isNotFound());
    }

    private Long teamId(String name) {
        return jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = ?", Long.class, name);
    }

    private Long ticketId(String title) {
        return jdbcTemplate.queryForObject("SELECT id FROM tickets WHERE title = ?", Long.class, title);
    }

    private RequestPostProcessor token(String keycloakId, String role, String... permissions) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role)))
                        .claim("resource_access", Map.of("tickethub-api", Map.of("roles", List.of(permissions)))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
