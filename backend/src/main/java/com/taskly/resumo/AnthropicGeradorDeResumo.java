package com.taskly.resumo;

import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.taskly.resumo.ResumoDtos.DadosDaSemana;

/** Gera o resumo pela API de mensagens da Anthropic. */
class AnthropicGeradorDeResumo implements GeradorDeResumo, AutoCloseable {

	private static final Logger log = LoggerFactory.getLogger(AnthropicGeradorDeResumo.class);

	private static final String FALHA = "Não foi possível gerar o resumo agora. Tente novamente em instantes.";

	private final AnthropicClient client;
	private final IaProperties propriedades;

	AnthropicGeradorDeResumo(AnthropicClient client, IaProperties propriedades) {
		this.client = client;
		this.propriedades = propriedades;
	}

	@Override
	public String gerar(DadosDaSemana dados) {
		MessageCreateParams params = MessageCreateParams.builder()
			.model(propriedades.modelo())
			.maxTokens(16000L)
			// Resumir dados já organizados é tarefa simples: esforço baixo responde mais rápido e gasta menos.
			.outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
			.system(PromptDoResumo.INSTRUCOES)
			.addUserMessage(PromptDoResumo.dados(dados))
			// Se o modelo recusar o pedido, a própria API tenta de novo com o modelo alternativo padrão.
			.putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
			.putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
			.build();

		Message resposta;
		try {
			resposta = client.messages().create(params);
		}
		catch (AnthropicException ex) {
			log.warn("Falha ao gerar o resumo do projeto {}: {}", dados.projetoId(), ex.getMessage());
			throw new ResumoIndisponivelException(FALHA, ex);
		}

		if (resposta.stopReason().filter(StopReason.REFUSAL::equals).isPresent()) {
			log.warn("Pedido de resumo do projeto {} recusado: {}", dados.projetoId(), resposta.stopDetails());
			throw new ResumoIndisponivelException(FALHA);
		}
		String texto = resposta.content().stream()
			.flatMap(bloco -> bloco.text().stream())
			.map(t -> t.text())
			.collect(Collectors.joining())
			.strip();
		if (texto.isEmpty()) {
			throw new ResumoIndisponivelException(FALHA);
		}
		return texto;
	}

	/** Chamado pelo Spring ao desligar: libera as conexões e threads do cliente HTTP. */
	@Override
	public void close() {
		client.close();
	}

}
