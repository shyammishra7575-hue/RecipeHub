package com.recipehub.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI recipeHubOpenApi() {
        return new OpenAPI().info(new Info()
                .title("RecipeHub API")
                .version("v1")
                .description("""
                        REST API for RecipeHub - Discover, Cook, and Share.

                        Authentication uses HttpOnly cookies. To try protected endpoints here:
                        1. Call `GET /api/v1/auth/csrf` (sets the XSRF-TOKEN cookie).
                        2. Call `POST /api/v1/auth/login`; the browser stores the auth cookies.
                        Swagger UI sends the CSRF header automatically.""")
                .license(new License().name("MIT")));
    }
}
