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
class TeamControllerTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void superUserSeesAllTeams() throws Exception {
        mockMvc.perform(get("/api/teams").with(token(ROOT_ID, "super_user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    @Test
    void teamAdminSeesOnlyHisTeam() throws Exception {
        mockMvc.perform(get("/api/teams").with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Support"))
                .andExpect(jsonPath("$.content[0].memberCount").value(2))
                .andExpect(jsonPath("$.content[0].teamAdmin.name").value("Lina"));
    }

    @Test
    void agentCannotListTeams() throws Exception {
        mockMvc.perform(get("/api/teams").with(token(KARIM_ID, "agent")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teamAdminCannotSeeAnotherTeam() throws Exception {
        Long reseauId = teamId("Réseau");
        mockMvc.perform(get("/api/teams/" + reseauId).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teamAdminSeesHisTeamDetail() throws Exception {
        Long supportId = teamId("Support");
        mockMvc.perform(get("/api/teams/" + supportId).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2))
                .andExpect(jsonPath("$.ticketsByAgent[0].agentName").value("Karim"));
    }

    @Test
    void searchFiltersByName() throws Exception {
        mockMvc.perform(get("/api/teams?search=rés").with(token(ROOT_ID, "super_user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Réseau"));
    }

    @Test
    void unknownTeamReturns404() throws Exception {
        mockMvc.perform(get("/api/teams/999999").with(token(ROOT_ID, "super_user")))
                .andExpect(status().isNotFound());
    }

    private Long teamId(String name) {
        return jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = ?", Long.class, name);
    }

    private RequestPostProcessor token(String keycloakId, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
