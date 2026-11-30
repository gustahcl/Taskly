package com.taskly.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.taskly.ApiIntegrationTest;
import com.taskly.usuario.Perfil;

/** Dashboard e relatório de horas em CSV contra um PostgreSQL real. */
class DashboardIntegrationTest extends ApiIntegrationTest {

	private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

	private Conta gestor;
	private Conta colaborador;
	private Conta estranho;
	private long projeto;
	private long outroProjeto;

	/**
	 * Projeto "Portal" com um quadro de 3 colunas (A fazer, Em andamento, Concluído) e 4 tarefas:
	 * uma atrasada em "A fazer", uma no prazo em "Em andamento" e duas em "Concluído" (uma delas com prazo vencido,
	 * que não conta como atrasada). O gestor tem ainda um segundo projeto, de que o colaborador não participa.
	 */
	@BeforeEach
	void prepararProjetos() throws Exception {
		gestor = conta("Gil", Perfil.GERENTE);
		colaborador = conta("Cora", Perfil.MEMBRO);
		estranho = conta("Esther", Perfil.MEMBRO);
		projeto = id(post(gestor, "/api/projetos", "{\"nome\":\"Portal\",\"cliente\":\"ACME\"}"), "$.id");
		post(gestor, "/api/projetos/{id}/membros", "{\"usuarioId\":%d}".formatted(colaborador.id()), projeto)
			.andExpect(status().isCreated());
		long quadro = id(post(gestor, "/api/projetos/{id}/quadros", "{\"nome\":\"Sprint 1\"}", projeto), "$.id");
		var colunas = get(gestor, "/api/quadros/{id}", quadro);
		long aFazer = id(colunas, "$.colunas[0].id");
		long andamento = id(colunas, "$.colunas[1].id");
		long concluido = id(colunas, "$.colunas[2].id");

		long login = tarefa(aFazer, "Login", HOJE.minusDays(3));
		tarefa(andamento, "Cadastro", HOJE.plusDays(5));
		tarefa(concluido, "Setup", HOJE.minusDays(10));
		tarefa(concluido, "Deploy", null);

		post(colaborador, "/api/tarefas/{id}/apontamentos", horas(HOJE, 90, "Tela; validação"), login)
			.andExpect(status().isCreated());
		post(gestor, "/api/tarefas/{id}/apontamentos", horas(HOJE.minusDays(1), 30, "=Revisão"), login)
			.andExpect(status().isCreated());

		outroProjeto = id(post(gestor, "/api/projetos", "{\"nome\":\"Intranet\"}"), "$.id");
		long quadro2 = id(post(gestor, "/api/projetos/{id}/quadros", "{\"nome\":\"Geral\"}", outroProjeto), "$.id");
		long coluna2 = id(get(gestor, "/api/quadros/{id}", quadro2), "$.colunas[0].id");
		long manual = tarefa(coluna2, "Manual", null);
		post(gestor, "/api/tarefas/{id}/apontamentos", horas(HOJE, 60, "Escrita"), manual)
			.andExpect(status().isCreated());
	}

	private long tarefa(long coluna, String titulo, LocalDate prazo) throws Exception {
		String json = prazo == null ? "{\"titulo\":\"%s\"}".formatted(titulo)
				: "{\"titulo\":\"%s\",\"prazo\":\"%s\"}".formatted(titulo, prazo);
		return id(post(gestor, "/api/colunas/{id}/tarefas", json, coluna).andExpect(status().isCreated()), "$.id");
	}

	private static String horas(LocalDate data, int minutos, String descricao) {
		return """
				{"data":"%s","minutos":%d,"descricao":"%s"}""".formatted(data, minutos, descricao);
	}

	@Test
	void dashboardDoProjetoMostraStatusAtrasadasEHoras() throws Exception {
		get(colaborador, "/api/dashboard?projetoId={id}", projeto)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.inicio").value(HOJE.minusDays(29).toString()))
			.andExpect(jsonPath("$.fim").value(HOJE.toString()))
			.andExpect(jsonPath("$.resumo.projetos").value(1))
			.andExpect(jsonPath("$.resumo.tarefas").value(4))
			.andExpect(jsonPath("$.resumo.concluidas").value(2))
			.andExpect(jsonPath("$.resumo.atrasadas").value(1))
			.andExpect(jsonPath("$.resumo.minutosNoPeriodo").value(120))
			.andExpect(jsonPath("$.tarefasPorStatus[*].status").value(contains("A fazer", "Em andamento", "Concluído")))
			.andExpect(jsonPath("$.tarefasPorStatus[*].quantidade").value(contains(1, 1, 2)))
			.andExpect(jsonPath("$.horasPorProjeto[0].nome").value("Portal"))
			.andExpect(jsonPath("$.horasPorProjeto[0].minutos").value(120))
			.andExpect(jsonPath("$.horasPorDia", hasSize(30)))
			.andExpect(jsonPath("$.horasPorDia[29].minutos").value(90))
			.andExpect(jsonPath("$.horasPorDia[28].minutos").value(30))
			.andExpect(jsonPath("$.atrasadas[0].titulo").value("Login"))
			.andExpect(jsonPath("$.atrasadas[0].diasDeAtraso").value(3))
			.andExpect(jsonPath("$.atrasadas[0].coluna").value("A fazer"))
			.andExpect(jsonPath("$.atrasadas[0].projetoNome").value("Portal"));
	}

	@Test
	void semFiltroSomaOsProjetosVisiveisAoUsuario() throws Exception {
		get(gestor, "/api/dashboard")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.resumo.projetos").value(2))
			.andExpect(jsonPath("$.resumo.tarefas").value(5))
			.andExpect(jsonPath("$.resumo.minutosNoPeriodo").value(180))
			.andExpect(jsonPath("$.horasPorProjeto[*].nome").value(contains("Portal", "Intranet")));

		// O colaborador só participa do Portal.
		get(colaborador, "/api/dashboard")
			.andExpect(jsonPath("$.resumo.projetos").value(1))
			.andExpect(jsonPath("$.resumo.minutosNoPeriodo").value(120));

		// Quem não participa de nada vê um dashboard vazio, e projetos alheios "não existem".
		get(estranho, "/api/dashboard")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.resumo.tarefas").value(0))
			.andExpect(jsonPath("$.horasPorDia", hasSize(30)));
		get(estranho, "/api/dashboard?projetoId={id}", projeto).andExpect(status().isNotFound());
	}

	@Test
	void filtraHorasPeloPeriodo() throws Exception {
		get(gestor, "/api/dashboard?inicio={i}&fim={f}", HOJE.minusDays(1), HOJE.minusDays(1))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.resumo.minutosNoPeriodo").value(30))
			.andExpect(jsonPath("$.horasPorDia", hasSize(1)))
			// Status e atrasadas não dependem do período.
			.andExpect(jsonPath("$.resumo.tarefas").value(5));

		get(gestor, "/api/dashboard?inicio={i}", HOJE).andExpect(status().isUnprocessableContent());
		get(gestor, "/api/dashboard?inicio={i}&fim={f}", HOJE, HOJE.minusDays(1)).andExpect(status().isUnprocessableContent());
	}

	@Test
	void relatorioCsvTrazOsApontamentosDosProjetosGeridos() throws Exception {
		var resposta = get(gestor, "/api/apontamentos/relatorio.csv?inicio={i}&fim={f}", HOJE.minusDays(7), HOJE)
			.andExpect(status().isOk())
			.andExpect(header().string("Content-Type", startsWith("text/csv")))
			.andExpect(header().string("Content-Disposition",
					"attachment; filename=\"horas_%s_a_%s.csv\"".formatted(HOJE.minusDays(7), HOJE)))
			.andReturn().getResponse();
		String csv = new String(resposta.getContentAsByteArray(), StandardCharsets.UTF_8);
		String[] linhas = csv.split("\r\n");

		assertThat(csv).startsWith("\uFEFFData;Projeto;Cliente;");
		assertThat(linhas).hasSize(4);
		// Ordem: data, projeto, pessoa. Campo com ";" vai entre aspas e "=" no começo é neutralizado.
		assertThat(linhas[1])
			.contains("Portal;ACME;Sprint 1;Login;Gil;").endsWith(";30;0,50;'=Revisão");
		assertThat(linhas[2]).contains(";Intranet;;Geral;Manual;Gil;");
		assertThat(linhas[3]).endsWith(";90;1,50;\"Tela; validação\"");

		get(gestor, "/api/apontamentos/relatorio.csv?projetoId={id}&inicio={i}&fim={f}", outroProjeto, HOJE, HOJE)
			.andExpect(content().string(not(containsString("Portal"))));
	}

	@Test
	void relatorioCsvRespeitaOPapelNoProjeto() throws Exception {
		// Colaborador não gere nenhum projeto: o CSV sai só com o cabeçalho; filtrando um projeto, 403.
		String csv = get(colaborador, "/api/apontamentos/relatorio.csv").andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		assertThat(csv.split("\r\n")).hasSize(1);
		get(colaborador, "/api/apontamentos/relatorio.csv?projetoId={id}", projeto).andExpect(status().isForbidden());
	}

}
