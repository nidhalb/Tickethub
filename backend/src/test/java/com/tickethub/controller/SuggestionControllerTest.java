package com.tickethub.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tickethub.config.SecurityConfig;

@SpringBootTest
@AutoConfigureMockMvc
class SuggestionControllerTest {

    private static final String BODY = "{\"title\": \"Serveur en panne\", \"description\": \"Tout le monde est bloqué\"}";

    private static String mode = "ok";
    private static final HttpServer fakeMl = startFakeMl();

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void mlUrl(DynamicPropertyRegistry registry) {
        registry.add("ml.url", () -> "http://localhost:" + fakeMl.getAddress().getPort());
    }

    @AfterAll
    static void stopFakeMl() {
        fakeMl.stop(0);
    }

    @Test
    void returnsTheSuggestionOfTheService() throws Exception {
        mode = "ok";

        mockMvc.perform(suggest().with(token("agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.confidence").value(0.81))
                .andExpect(jsonPath("$.topWords[0]").value("panne"))
                .andExpect(jsonPath("$.modelVersion").value("1.0.0"))
                .andExpect(jsonPath("$.message").doesNotExist());
    }

    @Test
    void noSuggestionWhenTheServiceDoesNotAnswerInTime() throws Exception {
        mode = "slow";

        long start = System.currentTimeMillis();
        mockMvc.perform(suggest().with(token("agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").doesNotExist())
                .andExpect(jsonPath("$.message").value("suggestion indisponible"));

        assertThat(System.currentTimeMillis() - start).isLessThan(3000);
    }

    @Test
    void noSuggestionWhenTheServiceFails() throws Exception {
        mode = "error";

        mockMvc.perform(suggest().with(token("team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").doesNotExist())
                .andExpect(jsonPath("$.message").value("suggestion indisponible"));
    }

    @Test
    void titleIsRequired() throws Exception {
        mockMvc.perform(post("/api/tickets/suggest").with(token("agent"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void suggestionNeedsAToken() throws Exception {
        mockMvc.perform(suggest())
                .andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder suggest() {
        return post("/api/tickets/suggest").contentType(MediaType.APPLICATION_JSON).content(BODY);
    }

    private RequestPostProcessor token(String role) {
        return jwt()
                .jwt(jwt -> jwt.subject("test-user")
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }

    private static HttpServer startFakeMl() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
            server.createContext("/suggest", SuggestionControllerTest::answer);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(HttpExchange exchange) throws IOException {
        if (mode.equals("slow")) {
            sleep(3000);
        }
        int status = mode.equals("error") ? 500 : 200;
        byte[] body = ("{\"priority\": \"CRITICAL\", \"confidence\": 0.81, "
                + "\"top_words\": [\"panne\", \"bloque\"], \"model_version\": \"1.0.0\"}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
