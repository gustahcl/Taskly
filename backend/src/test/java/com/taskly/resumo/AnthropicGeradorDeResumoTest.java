package com.taskly.resumo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import com.taskly.resumo.ResumoDtos.DadosDaSemana;

/** O gerador contra um servidor HTTP local que imita a API de mensagens (nenhuma chamada real é feita). */
class AnthropicGeradorDeResumoTest {

	private static final DadosDaSemana DADOS = new DadosDaSemana(7L, "Portal", null, LocalDate.of(2026, 11, 28),
			LocalDate.of(2026, 12, 4), List.of(), 0, List.of(), List.of(), 0, List.of());

	private HttpServer servidor;
	private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
	private final AtomicReference<String> betaRecebido = new AtomicReference<>();
	private volatile int status = 200;
	private volatile String resposta;
	private AnthropicGeradorDeResumo gerador;

	@BeforeEach
	void subirServidor() throws IOException {
		servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		servidor.createContext("/v1/messages", troca -> {
			corpoRecebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			betaRecebido.set(troca.getRequestHeaders().getFirst("anthropic-beta"));
			byte[] corpo = resposta.getBytes(StandardCharsets.UTF_8);
			troca.getResponseHeaders().add("Content-Type", "application/json");
			troca.sendResponseHeaders(status, corpo.length);
			troca.getResponseBody().write(corpo);
			troca.close();
		});
		servidor.start();
		var client = AnthropicOkHttpClient.builder()
			.apiKey("chave-de-teste")
			.baseUrl("http://127.0.0.1:" + servidor.getAddress().getPort())
			.maxRetries(0)
			.build();
		gerador = new AnthropicGeradorDeResumo(client,
				new IaProperties("chave-de-teste", "claude-opus-5-5", Duration.ofSeconds(5)));
	}

	@AfterEach
	void derrubarServidor() {
		gerador.close();
		servidor.stop(0);
	}

	private static String mensagem(String stopReason, String conteudo) {
		return """
				{"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-5",
				 "content":%s,"stop_reason":"%s","stop_sequence":null,
				 "usage":{"input_tokens":10,"output_tokens":5}}""".formatted(conteudo, stopReason);
	}

	@Test
	void enviaInstrucoesEDadosEDevolveOTexto() {
		resposta = mensagem("end_turn", """
				[{"type":"thinking","thinking":"","signature":"x"},
				 {"type":"text","text":"  Semana produtiva.\\n\\n### Entregas\\n- Deploy  "}]""");

		String texto = gerador.gerar(DADOS);

		assertThat(texto).isEqualTo("Semana produtiva.\n\n### Entregas\n- Deploy");
		String corpo = corpoRecebido.get();
		assertThat((String) JsonPath.read(corpo, "$.model")).isEqualTo("claude-opus-5-5");
		assertThat((String) JsonPath.read(corpo, "$.output_config.effort")).isEqualTo("low");
		assertThat((String) JsonPath.read(corpo, "$.fallbacks")).isEqualTo("default");
		assertThat((String) JsonPath.read(corpo, "$.system")).isEqualTo(PromptDoResumo.INSTRUCOES);
		assertThat((String) JsonPath.read(corpo, "$.messages[0].content")).startsWith("Projeto: Portal");
		assertThat(betaRecebido.get()).contains("server-side-fallback-2026-07-01");
	}

	@Test
	void recusaViraResumoIndisponivel() {
		resposta = mensagem("refusal", "[]");

		assertThatThrownBy(() -> gerador.gerar(DADOS)).isInstanceOf(ResumoIndisponivelException.class);
	}

	@Test
	void erroDaApiViraResumoIndisponivel() {
		status = 529;
		resposta = """
				{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}""";

		assertThatThrownBy(() -> gerador.gerar(DADOS)).isInstanceOf(ResumoIndisponivelException.class)
			.hasMessageContaining("Tente novamente");
	}

}
