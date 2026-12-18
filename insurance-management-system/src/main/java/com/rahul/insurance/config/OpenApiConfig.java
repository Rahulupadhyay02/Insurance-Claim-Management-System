package com.rahul.insurance.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI at /swagger-ui.html, with a padlock button to paste a JWT.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI insuranceOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("Insurance Claim Management System API")
                .version("2.0.0")
                .description("Claims platform with JWT auth, role-based access and an AI risk engine."))
            .components(new Components().addSecuritySchemes("bearerAuth",
                new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
