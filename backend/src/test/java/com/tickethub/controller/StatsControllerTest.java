package com.tickethub.controller;

import static org.assertj.core.api.Assertions.assertThat;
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
class StatsControllerTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String SOFIA_ID = "691a48d3-1b4b-404d-8779-0eab784d4c5b";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void statsCountActiveTickets() throws Exception {
        mockMvc.perform(get("/api/stats").with(token(SOFIA_ID, "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(46))
                .andExpect(jsonPath("$.byStatus.OPEN").value(26))
                .andExpect(jsonPath("$.byTeam[?(@.teamName == 'Support')].ticketCount").value(20))
                .andExpect(jsonPath("$.byTeam[?(@.teamName == 'Réseau')].ticketCount").value(14))
                .andExpect(jsonPath("$.agents[0].agentName").value("Karim"))
                .andExpect(jsonPath("$.agents[1].agentName").value("Sofia"));
    }

    @Test
    void statsAreTheSameForEveryone() throws Exception {
        String forRoot = mockMvc.perform(get("/api/stats").with(token(ROOT_ID, "super_user")))
                .andReturn().getResponse().getContentAsString();
        String forAgent = mockMvc.perform(get("/api/stats").with(token(SOFIA_ID, "agent")))
                .andReturn().getResponse().getContentAsString();

        assertThat(forAgent).isEqualTo(forRoot);
        assertThat(forAgent).doesNotContain("title", "description");
    }

    @Test
    void deletedTicketIsNotCounted() throws Exception {
        jdbcTemplate.update("UPDATE tickets SET deleted_at = now() WHERE title = 'Demande de second écran'");

        mockMvc.perform(get("/api/stats").with(token(SOFIA_ID, "agent")))
                .andExpect(jsonPath("$.total").value(45))
                .andExpect(jsonPath("$.byStatus.OPEN").value(25));
    }

    @Test
    void statsNeedAToken() throws Exception {
        mockMvc.perform(get("/api/stats"))
                .andExpect(status().isUnauthorized());
    }

    private RequestPostProcessor token(String keycloakId, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
