package com.taskly.temporeal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.jayway.jsonpath.JsonPath;
import com.taskly.ApiIntegrationTest;
import com.taskly.usuario.Perfil;

/** Conexão STOMP real: autenticação no CONNECT, permissão por quadro e eventos publicados após o commit. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TempoRealIntegrationTest extends ApiIntegrationTest {

	private static final long ESPERA_SEGUNDOS = 5;

	@LocalServerPort
	private int porta;

	@Autowired
	private SimpUserRegistry usuarios;

	private WebSocketStompClient cliente;
	private Conta gestor;
	private Conta colaborador;
	private Conta estranho;
	private long quadro;
	private long aFazer;
	private long emAndamento;

	@BeforeEach
	void preparar() throws Exception {
		cliente = new WebSocketStompClient(new StandardWebSocketClient());
		cliente.setMessageConverter(new JacksonJsonMessageConverter());

		gestor = conta("Gil", Perfil.GERENTE);
		colaborador = conta("Cora", Perfil.MEMBRO);
		estranho = conta("Esther", Perfil.MEMBRO);
		long projeto = id(post(gestor, "/api/projetos", "{\"nome\":\"Tempo real\"}"), "$.id");
		post(gestor, "/api/projetos/{id}/membros", "{\"usuarioId\":%d}".formatted(colaborador.id()), projeto)
			.andExpect(status().isCreated());
		String corpo = post(gestor, "/api/projetos/{id}/quadros", "{\"nome\":\"Sprint\"}", projeto)
			.andReturn().getResponse().getContentAsString();
		quadro = ((Number) JsonPath.read(corpo, "$.id")).longValue();
		aFazer = ((Number) JsonPath.read(corpo, "$.colunas[0].id")).longValue();
		emAndamento = ((Number) JsonPath.read(corpo, "$.colunas[1].id")).longValue();
	}

	@AfterEach
	void encerrar() {
		cliente.stop();
	}

	@Test
	void membroRecebeOsEventosDoQuadroFeitosPorOutraPessoa() throws Exception {
		BlockingQueue<Map<String, Object>> eventos = assinar(conectar(gestor.token()), quadro);

		long tarefa = id(post(colaborador, "/api/colunas/{id}/tarefas", "{\"titulo\":\"Nova\"}", aFazer)
			.andExpect(status().isCreated()), "$.id");
		patch(colaborador, "/api/tarefas/{id}/mover", "{\"colunaId\":%d,\"posicao\":0}".formatted(emAndamento), tarefa)
			.andExpect(status().isOk());
		post(colaborador, "/api/tarefas/{id}/comentarios", "{\"texto\":\"Feito\"}", tarefa)
			.andExpect(status().isCreated());
		put(gestor, "/api/colunas/{id}", "{\"nome\":\"Backlog\"}", aFazer).andExpect(status().isOk());

		assertThat(List.of(proximo(eventos), proximo(eventos), proximo(eventos), proximo(eventos)))
			.extracting(e -> e.get("tipo"))
			.containsExactly("TAREFA_CRIADA", "TAREFA_MOVIDA", "COMENTARIOS_ALTERADOS", "QUADRO_ALTERADO");
	}

	@Test
	void eventoTrazOQuadroATarefaEQuemAlterou() throws Exception {
		BlockingQueue<Map<String, Object>> eventos = assinar(conectar(gestor.token()), quadro);

		long tarefa = id(post(colaborador, "/api/colunas/{id}/tarefas", "{\"titulo\":\"Nova\"}", aFazer), "$.id");

		Map<String, Object> evento = proximo(eventos);
		assertThat(((Number) evento.get("quadroId")).longValue()).isEqualTo(quadro);
		assertThat(((Number) evento.get("tarefaId")).longValue()).isEqualTo(tarefa);
		assertThat(((Number) evento.get("usuarioId")).longValue()).isEqualTo(colaborador.id());
	}

	@Test
	void operacaoRecusadaNaoGeraEvento() throws Exception {
		BlockingQueue<Map<String, Object>> eventos = assinar(conectar(gestor.token()), quadro);
		long tarefa = id(post(gestor, "/api/colunas/{id}/tarefas", "{\"titulo\":\"Do gestor\"}", aFazer), "$.id");
		proximo(eventos);

		// O colaborador não criou a tarefa nem é gestor: a exclusão é negada e nada é publicado.
		delete(colaborador, "/api/tarefas/{id}", tarefa).andExpect(status().isForbidden());

		assertThat(eventos.poll(1, TimeUnit.SECONDS)).isNull();
	}

	@Test
	void conexaoSemTokenOuComTokenInvalidoERecusada() {
		assertThatThrownBy(() -> conectar(null)).isInstanceOf(ExecutionException.class);
		assertThatThrownBy(() -> conectar("token-invalido")).isInstanceOf(ExecutionException.class);
	}

	@Test
	void quemNaoParticipaDoProjetoNaoConsegueAssinarOQuadro() throws Exception {
		CompletableFuture<StompHeaders> erro = new CompletableFuture<>();
		StompSession sessao = conectar(estranho.token(), erro);
		BlockingQueue<Map<String, Object>> eventos = new LinkedBlockingQueue<>();
		sessao.subscribe(EventoQuadro.TOPICO_QUADROS + quadro, coletor(eventos));

		assertThat(erro.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS)).isNotNull();
		post(gestor, "/api/colunas/{id}/tarefas", "{\"titulo\":\"Secreta\"}", aFazer).andExpect(status().isCreated());
		assertThat(eventos.poll(1, TimeUnit.SECONDS)).isNull();
	}

	private StompSession conectar(String token) throws Exception {
		return conectar(token, new CompletableFuture<>());
	}

	/** Abre a sessão STOMP mandando o token no CONNECT; frames ERROR do servidor completam {@code erro}. */
	private StompSession conectar(String token, CompletableFuture<StompHeaders> erro) throws Exception {
		StompHeaders connect = new StompHeaders();
		if (token != null) {
			connect.add("Authorization", "Bearer " + token);
		}
		StompSessionHandlerAdapter handler = new StompSessionHandlerAdapter() {
			@Override
			public void handleFrame(StompHeaders headers, Object payload) {
				erro.complete(headers);
			}

			@Override
			public void handleTransportError(StompSession session, Throwable exception) {
				erro.complete(new StompHeaders());
			}

			@Override
			public void handleException(StompSession s, StompCommand c, StompHeaders h, byte[] p, Throwable e) {
				erro.complete(h);
			}
		};
		return cliente
			.connectAsync("ws://localhost:{porta}" + WebSocketConfig.ENDPOINT, new WebSocketHttpHeaders(), connect,
					handler, porta)
			.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
	}

	private BlockingQueue<Map<String, Object>> assinar(StompSession sessao, long quadroId) throws Exception {
		BlockingQueue<Map<String, Object>> eventos = new LinkedBlockingQueue<>();
		String destino = EventoQuadro.TOPICO_QUADROS + quadroId;
		sessao.subscribe(destino, coletor(eventos));
		// O broker simples não manda RECEIPT: espera a assinatura aparecer no registro antes de gerar eventos.
		long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(ESPERA_SEGUNDOS);
		while (usuarios.findSubscriptions(a -> destino.equals(a.getDestination())).isEmpty()) {
			assertThat(System.nanoTime()).as("assinatura registrada").isLessThan(limite);
			Thread.sleep(20);
		}
		return eventos;
	}

	private static StompFrameHandler coletor(BlockingQueue<Map<String, Object>> eventos) {
		return new StompFrameHandler() {
			@Override
			public Type getPayloadType(StompHeaders headers) {
				return Map.class;
			}

			@Override
			@SuppressWarnings("unchecked")
			public void handleFrame(StompHeaders headers, Object payload) {
				eventos.add((Map<String, Object>) payload);
			}
		};
	}

	private static Map<String, Object> proximo(BlockingQueue<Map<String, Object>> eventos) throws InterruptedException {
		Map<String, Object> evento = eventos.poll(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
		assertThat(evento).as("evento recebido pelo WebSocket").isNotNull();
		return evento;
	}

}
