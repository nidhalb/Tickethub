package com.tickethub.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI(@Value("${keycloak.public-url}") String keycloakUrl) {
        String oidcUrl = keycloakUrl + "/realms/tickethub/protocol/openid-connect";

        OAuthFlow loginFlow = new OAuthFlow()
                .authorizationUrl(oidcUrl + "/auth")
                .tokenUrl(oidcUrl + "/token");

        SecurityScheme keycloak = new SecurityScheme()
                .type(SecurityScheme.Type.OAUTH2)
                .flows(new OAuthFlows().authorizationCode(loginFlow));

        return new OpenAPI()
                .info(new Info().title("TicketHub API").version("1.0"))
                .addServersItem(new Server().url("/"))
                .components(new Components().addSecuritySchemes("keycloak", keycloak))
                .addSecurityItem(new SecurityRequirement().addList("keycloak"));
    }
}
