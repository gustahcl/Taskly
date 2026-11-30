package com.taskly.config;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.taskly.ApiIntegrationTest;

/** A documentação da API é pública e lista as rotas com o esquema de autenticação JWT. */
class OpenApiIntegrationTest extends ApiIntegrationTest {

	@Test
	void documentacaoEhPublicaETrazAsRotas() throws Exception {
		mvc.perform(MockMvcRequestBuilders.get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.info.title").value("Taskly API"))
			.andExpect(jsonPath("$.paths['/api/dashboard']").exists())
			.andExpect(jsonPath("$.paths['/api/auth/login']").exists())
			.andExpect(jsonPath("$.components.securitySchemes.bearer-jwt.scheme").value("bearer"));

		mvc.perform(MockMvcRequestBuilders.get("/swagger-ui/index.html")).andExpect(status().isOk());
	}

}
