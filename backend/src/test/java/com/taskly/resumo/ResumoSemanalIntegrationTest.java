package com.taskly.resumo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.taskly.ApiIntegrationTest;
import com.taskly.resumo.ResumoDtos.DadosDaSemana;
import com.taskly.usuario.Perfil;

/** Resumo semanal contra um PostgreSQL real; a IA é substituída por um mock. */
class ResumoSemanalIntegrationTest extends ApiIntegrationTest {

	private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

	@MockitoBean
	private GeradorDeResumo gerador;

	private Conta gestor;
	private Conta membro;
	private Conta estranho;
	private long projeto;

	/**
	 * Projeto "Portal" com um quadro de 3 colunas e 4 tarefas: "Login" atrasada em "A fazer"; "Cadastro" foi para
	 * "Concluído" e voltou para "Em andamento"; "Deploy" foi movida para "Concluído" e ficou; "Setup" foi criada
	 * direto em "Concluído" (sem movimentação, então não conta como concluída na semana).
	 */
	@BeforeEach
	void prepararProjeto() throws Exception {
		gestor = conta("Gil", Perfil.GERENTE);
		membro = conta("Cora", Perfil.MEMBRO);
		estranho = conta("Esther", Perfil.MEMBRO);
		projeto = id(post(gestor, "/api/projetos", "{\"nome\":\"Portal\",\"cliente\":\"ACME\"}"), "$.id");
		post(gestor, "/api/projetos/{id}/membros", "{\"usuarioId\":%d}".formatted(membro.id()), projeto)
			.andExpect(status().isCreated());
		long quadro = id(post(gestor, "/api/projetos/{id}/quadros", "{\"nome\":\"Sprint 1\"}", projeto), "$.id");
		var colunas = get(gestor, "/api/quadros/{id}", quadro);
		long aFazer = id(colunas, "$.colunas[0].id");
		long andamento = id(colunas, "$.colunas[1].id");
		long concluido = id(colunas, "$.colunas[2].id");

		long login = tarefa(aFazer, "{\"titulo\":\"Login\",\"prazo\":\"%s\",\"prioridade\":\"ALTA\"}"
			.formatted(HOJE.minusDays(2)));
		long cadastro = tarefa(aFazer, "{\"titulo\":\"Cadastro\"}");
		long deploy = tarefa(andamento, "{\"titulo\":\"Deploy\",\"responsavelId\":%d}".formatted(membro.id()));
		tarefa(concluido, "{\"titulo\":\"Setup\"}");

		mover(cadastro, concluido);
		mover(cadastro, andamento);
		mover(deploy, concluido);

		post(membro, "/api/tarefas/{id}/apontamentos",
				"{\"data\":\"%s\",\"minutos\":90,\"descricao\":\"Deploy\"}".formatted(HOJE), deploy)
			.andExpect(status().isCreated());
		post(gestor, "/api/tarefas/{id}/apontamentos",
				"{\"data\":\"%s\",\"minutos\":30}".formatted(HOJE.minusDays(1)), login)
			.andExpect(status().isCreated());
		// Fora da semana: não entra no resumo.
		post(gestor, "/api/tarefas/{id}/apontamentos",
				"{\"data\":\"%s\",\"minutos\":45}".formatted(HOJE.minusDays(7)), login)
			.andExpect(status().isCreated());
	}

	private long tarefa(long coluna, String json) throws Exception {
		return id(post(gestor, "/api/colunas/{id}/tarefas", json, coluna).andExpect(status().isCreated()), "$.id");
	}

	private void mover(long tarefa, long coluna) throws Exception {
		patch(gestor, "/api/tarefas/{id}/mover", "{\"colunaId\":%d,\"posicao\":0}".formatted(coluna), tarefa)
			.andExpect(status().isOk());
	}

	@Test
	void dadosReunemConcluidasAtrasadasEHorasDaSemana() throws Exception {
		get(membro, "/api/projetos/{id}/resumo-semanal/dados", projeto)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.projeto").value("Portal"))
			.andExpect(jsonPath("$.cliente").value("ACME"))
			.andExpect(jsonPath("$.inicio").value(HOJE.minusDays(6).toString()))
			.andExpect(jsonPath("$.fim").value(HOJE.toString()))
			.andExpect(jsonPath("$.tarefasCriadas").value(4))
			.andExpect(jsonPath("$.tarefasPorStatus[*].quantidade").value(contains(1, 1, 2)))
			.andExpect(jsonPath("$.concluidas", hasSize(1)))
			.andExpect(jsonPath("$.concluidas[0].titulo").value("Deploy"))
			.andExpect(jsonPath("$.concluidas[0].responsavel").value("Cora"))
			.andExpect(jsonPath("$.concluidas[0].concluidaEm").value(HOJE.toString()))
			.andExpect(jsonPath("$.atrasadas", hasSize(1)))
			.andExpect(jsonPath("$.atrasadas[0].titulo").value("Login"))
			.andExpect(jsonPath("$.atrasadas[0].diasDeAtraso").value(2))
			.andExpect(jsonPath("$.atrasadas[0].prioridade").value("ALTA"))
			.andExpect(jsonPath("$.minutos").value(120))
			.andExpect(jsonPath("$.horasPorPessoa[*].nome").value(contains("Cora", "Gil")))
			.andExpect(jsonPath("$.horasPorPessoa[*].minutos").value(contains(90, 30)));
		verify(gerador, never()).gerar(any());
	}

	@Test
	void gerarDevolveOTextoComOsDados() throws Exception {
		when(gerador.gerar(any())).thenReturn("Semana tranquila.");

		post(membro, "/api/projetos/{id}/resumo-semanal", "", projeto)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.texto").value("Semana tranquila."))
			.andExpect(jsonPath("$.geradoEm").isNotEmpty())
			.andExpect(jsonPath("$.dados.concluidas[0].titulo").value("Deploy"));

		ArgumentCaptor<DadosDaSemana> dados = ArgumentCaptor.forClass(DadosDaSemana.class);
		verify(gerador).gerar(dados.capture());
		assertThat(dados.getValue().projetoId()).isEqualTo(projeto);
	}

	@Test
	void falhaDaIaViraServicoIndisponivel() throws Exception {
		when(gerador.gerar(any())).thenThrow(new ResumoIndisponivelException("O resumo com IA não está configurado"));

		post(gestor, "/api/projetos/{id}/resumo-semanal", "", projeto)
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.detail").value("O resumo com IA não está configurado"));
	}

	@Test
	void quemNaoParticipaDoProjetoNaoVe() throws Exception {
		get(estranho, "/api/projetos/{id}/resumo-semanal/dados", projeto).andExpect(status().isNotFound());
		post(estranho, "/api/projetos/{id}/resumo-semanal", "", projeto).andExpect(status().isNotFound());
		verify(gerador, never()).gerar(any());
	}

}
