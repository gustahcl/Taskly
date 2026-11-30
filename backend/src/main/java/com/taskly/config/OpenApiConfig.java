package com.taskly.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Documentação da API (OpenAPI 3), servida em /v3/api-docs e navegável em /swagger-ui.html.
 * O botão "Authorize" aceita o access token devolvido por /api/auth/login.
 */
@Configuration
public class OpenApiConfig {

	private static final String ESQUEMA = "bearer-jwt";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
			.info(new Info().title("Taskly API")
				.version("1.0")
				.description("Gestão de projetos com quadros kanban, apontamento de horas e dashboard."))
			.components(new Components().addSecuritySchemes(ESQUEMA,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(ESQUEMA));
	}

}
