package com.tickethub.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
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
class TicketControllerTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";
    private static final String SOFIA_ID = "691a48d3-1b4b-404d-8779-0eab784d4c5b";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void superUserSeesAllActiveTickets() throws Exception {
        mockMvc.perform(get("/api/tickets").with(token(ROOT_ID, "super_user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(46));
    }

    @Test
    void agentSeesOnlyHisTeamTickets() throws Exception {
        mockMvc.perform(get("/api/tickets").with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(20))
                .andExpect(jsonPath("$.content[0].team.name").value("Support"));
    }

    @Test
    void filterByTeamOutsideScopeReturnsNothing() throws Exception {
        Long reseauId = teamId("Réseau");
        mockMvc.perform(get("/api/tickets?teamId=" + reseauId).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void filterByStatusAndPriority() throws Exception {
        mockMvc.perform(get("/api/tickets?status=OPEN").with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(8));

        mockMvc.perform(get("/api/tickets?priority=CRITICAL&status=IN_PROGRESS").with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Application de paie inaccessible"));
    }

    @Test
    void searchInTitleAndDescription() throws Exception {
        mockMvc.perform(get("/api/tickets?search=IMPRIMANTE").with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Imprimante du 2e étage bloquée"));
    }

    @Test
    void sortByTitle() throws Exception {
        mockMvc.perform(get("/api/tickets?sort=title,asc").with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Accès refusé au dossier partagé RH"));
    }

    @Test
    void unknownSortFieldReturns400() throws Exception {
        mockMvc.perform(get("/api/tickets?sort=foo").with(token(KARIM_ID, "agent")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void agentCanReadTicketOfHisTeam() throws Exception {
        Long id = ticketId("Webcam non détectée");
        mockMvc.perform(get("/api/tickets/" + id).with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.name").value("Karim"));
    }

    @Test
    void agentCannotReadTicketOfAnotherTeam() throws Exception {
        Long id = ticketId("Webcam non détectée");
        mockMvc.perform(get("/api/tickets/" + id).with(token(SOFIA_ID, "agent")))
                .andExpect(status().isForbidden());
    }

    @Test
    void deletedTicketIsNotFound() throws Exception {
        Long id = jdbcTemplate.queryForObject(
                "SELECT id FROM tickets WHERE deleted_at IS NOT NULL LIMIT 1", Long.class);
        mockMvc.perform(get("/api/tickets/" + id).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isNotFound());
    }

    private Long teamId(String name) {
        return jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = ?", Long.class, name);
    }

    private Long ticketId(String title) {
        return jdbcTemplate.queryForObject("SELECT id FROM tickets WHERE title = ?", Long.class, title);
    }

    private RequestPostProcessor token(String keycloakId, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
