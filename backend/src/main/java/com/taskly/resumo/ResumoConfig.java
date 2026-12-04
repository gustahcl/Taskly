package com.taskly.resumo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;

@Configuration
@EnableConfigurationProperties(IaProperties.class)
class ResumoConfig {

	private static final Logger log = LoggerFactory.getLogger(ResumoConfig.class);

	/** Sem chave configurada, o endpoint de geração responde 503; os dados da semana continuam disponíveis. */
	@Bean
	GeradorDeResumo geradorDeResumo(IaProperties propriedades) {
		if (!propriedades.configurada()) {
			log.info("taskly.ia.api-key não definida: o resumo semanal com IA fica desativado");
			return dados -> {
				throw new ResumoIndisponivelException("O resumo com IA não está configurado neste servidor");
			};
		}
		return new AnthropicGeradorDeResumo(AnthropicOkHttpClient.builder()
			.apiKey(propriedades.apiKey())
			.timeout(propriedades.timeout())
			.build(), propriedades);
	}

}
