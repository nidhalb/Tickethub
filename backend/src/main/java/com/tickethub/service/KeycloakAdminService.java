package com.tickethub.service;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class KeycloakAdminService {

    private static final Logger log = LoggerFactory.getLogger(KeycloakAdminService.class);
    private static final List<String> APP_ROLES = List.of("super_user", "team_admin", "agent");
    private static final String API_CLIENT = "tickethub-api";
    private static final String DELETE_PERMISSION = "tickets.delete";

    private final RestClient restClient;
    private final String realm;
    private final String clientId;
    private final String clientSecret;

    public KeycloakAdminService(
            @Value("${keycloak.server-url}") String serverUrl,
            @Value("${keycloak.realm}") String realm,
            @Value("${keycloak.admin-client-id}") String clientId,
            @Value("${keycloak.admin-client-secret}") String clientSecret) {
        this.restClient = RestClient.builder().baseUrl(serverUrl).build();
        this.realm = realm;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String createUser(String username, String email, String firstName, String lastName) {
        Map<String, Object> user = Map.of(
                "username", username,
                "email", email,
                "firstName", firstName,
                "lastName", lastName,
                "enabled", true,
                "emailVerified", true);
        try {
            URI location = restClient.post()
                    .uri("/admin/realms/{realm}/users", realm)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .body(user)
                    .retrieve()
                    .toBodilessEntity()
                    .getHeaders()
                    .getLocation();
            String path = location.getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        } catch (HttpClientErrorException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username or email already used in Keycloak");
        } catch (RestClientException e) {
            throw keycloakError(e);
        }
    }

    public void updateName(String userId, String firstName, String lastName) {
        updateUser(userId, Map.of("firstName", firstName, "lastName", lastName));
    }

    public void disableUser(String userId) {
        updateUser(userId, Map.of("enabled", false));
    }

    public void setAppRole(String userId, String roleName) {
        try {
            List<Map<String, Object>> oldRoles = getUserRealmRoles(userId).stream()
                    .filter(role -> APP_ROLES.contains(role.get("name")))
                    .toList();
            if (!oldRoles.isEmpty()) {
                restClient.method(HttpMethod.DELETE)
                        .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", realm, userId)
                        .headers(h -> h.setBearerAuth(getToken()))
                        .body(oldRoles)
                        .retrieve()
                        .toBodilessEntity();
            }

            Map<String, Object> newRole = restClient.get()
                    .uri("/admin/realms/{realm}/roles/{role}", realm, roleName)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            restClient.post()
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", realm, userId)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .body(List.of(newRole))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw keycloakError(e);
        }
    }

    public void setDeletePermission(String userId, boolean allowed) {
        try {
            String apiClientUuid = getApiClientUuid();
            Map<String, Object> permission = restClient.get()
                    .uri("/admin/realms/{realm}/clients/{client}/roles/{role}", realm, apiClientUuid, DELETE_PERMISSION)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            restClient.method(allowed ? HttpMethod.POST : HttpMethod.DELETE)
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/clients/{client}", realm, userId, apiClientUuid)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .body(List.of(permission))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw keycloakError(e);
        }
    }

    public boolean hasDeletePermission(String userId) {
        try {
            List<Map<String, Object>> roles = restClient.get()
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/clients/{client}/composite",
                            realm, userId, getApiClientUuid())
                    .headers(h -> h.setBearerAuth(getToken()))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return roles.stream().anyMatch(role -> DELETE_PERMISSION.equals(role.get("name")));
        } catch (RestClientException e) {
            throw keycloakError(e);
        }
    }

    public void sendSetPasswordEmail(String userId) {
        try {
            restClient.put()
                    .uri("/admin/realms/{realm}/users/{id}/execute-actions-email", realm, userId)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .body(List.of("UPDATE_PASSWORD"))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Could not send the set-password email to Keycloak user {}: {}", userId, e.getMessage());
        }
    }

    public void deleteUser(String userId) {
        try {
            restClient.delete()
                    .uri("/admin/realms/{realm}/users/{id}", realm, userId)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.error("Could not delete Keycloak user {}: {}", userId, e.getMessage());
        }
    }

    private void updateUser(String userId, Map<String, Object> changes) {
        try {
            restClient.put()
                    .uri("/admin/realms/{realm}/users/{id}", realm, userId)
                    .headers(h -> h.setBearerAuth(getToken()))
                    .body(changes)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw keycloakError(e);
        }
    }

    private List<Map<String, Object>> getUserRealmRoles(String userId) {
        return restClient.get()
                .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", realm, userId)
                .headers(h -> h.setBearerAuth(getToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    private String getApiClientUuid() {
        List<Map<String, Object>> clients = restClient.get()
                .uri("/admin/realms/{realm}/clients?clientId={clientId}", realm, API_CLIENT)
                .headers(h -> h.setBearerAuth(getToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (String) clients.get(0).get("id");
    }

    private String getToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);

        Map<String, Object> response = restClient.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", realm)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (String) response.get("access_token");
    }

    private ResponseStatusException keycloakError(RestClientException e) {
        log.error("Keycloak admin call failed: {}", e.getMessage());
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Keycloak error, please try again later");
    }
}
