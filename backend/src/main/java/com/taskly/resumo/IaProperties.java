package com.taskly.resumo;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Integração com o modelo de linguagem usado no resumo semanal.
 *
 * @param apiKey chave da API da Anthropic; sem ela o resumo fica indisponível (o resto do sistema funciona)
 * @param modelo identificador do modelo
 * @param timeout tempo máximo de espera por uma resposta
 */
@ConfigurationProperties(prefix = "taskly.ia")
public record IaProperties(String apiKey, String modelo, Duration timeout) {

	public IaProperties {
		if (modelo == null || modelo.isBlank()) {
			modelo = "claude-opus-5-5";
		}
		if (timeout == null) {
			timeout = Duration.ofMinutes(2);
		}
	}

	public boolean configurada() {
		return apiKey != null && !apiKey.isBlank();
	}

}
