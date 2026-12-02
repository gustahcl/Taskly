package com.taskly.historico;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;
import com.taskly.ApiIntegrationTest;
import com.taskly.usuario.Perfil;

/** Histórico de alterações das tarefas e do projeto, contra um PostgreSQL real. */
class HistoricoIntegrationTest extends ApiIntegrationTest {

	private Conta gestor;
	private Conta colaborador;
	private Conta estranho;
	private long projeto;
	private long quadro;
	private long aFazer;
	private long emAndamento;

	@BeforeEach
	void prepararQuadro() throws Exception {
		gestor = conta("Gil", Perfil.GERENTE);
		colaborador = conta("Cora", Perfil.MEMBRO);
		estranho = conta("Esther", Perfil.MEMBRO);
		projeto = id(post(gestor, "/api/projetos", "{\"nome\":\"Auditoria\"}"), "$.id");
		post(gestor, "/api/projetos/{id}/membros", "{\"usuarioId\":%d}".formatted(colaborador.id()), projeto)
			.andExpect(status().isCreated());
		String corpo = post(gestor, "/api/projetos/{id}/quadros", "{\"nome\":\"Sprint 1\"}", projeto)
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		quadro = ((Number) JsonPath.read(corpo, "$.id")).longValue();
		aFazer = ((Number) JsonPath.read(corpo, "$.colunas[0].id")).longValue();
		emAndamento = ((Number) JsonPath.read(corpo, "$.colunas[1].id")).longValue();
	}

	@Test
	void registraQuemMudouOQueNaTarefa() throws Exception {
		long t = id(post(colaborador, "/api/colunas/{id}/tarefas", """
				{"titulo":"Login","prioridade":"MEDIA"}""", aFazer).andExpect(status().isCreated()), "$.id");

		put(colaborador, "/api/tarefas/{id}", """
				{"titulo":"Login social","descricao":"Google","prioridade":"ALTA","prazo":"2026-12-20",
				 "responsavelId":%d}""".formatted(colaborador.id()), t)
			.andExpect(status().isOk());
		// Salvar sem mudar nada não gera registro.
		put(colaborador, "/api/tarefas/{id}", """
				{"titulo":"Login social","descricao":"Google","prioridade":"ALTA","prazo":"2026-12-20",
				 "responsavelId":%d}""".formatted(colaborador.id()), t)
			.andExpect(status().isOk());
		// Reordenar na mesma coluna também não; trocar de coluna sim.
		patch(colaborador, "/api/tarefas/{id}/mover", "{\"colunaId\":%d,\"posicao\":0}".formatted(aFazer), t)
			.andExpect(status().isOk());
		patch(gestor, "/api/tarefas/{id}/mover", "{\"colunaId\":%d,\"posicao\":0}".formatted(emAndamento), t)
			.andExpect(status().isOk());
		post(gestor, "/api/tarefas/{id}/comentarios", "{\"texto\":\"Bora\"}", t).andExpect(status().isCreated());

		get(colaborador, "/api/tarefas/{id}/historico", t)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].acao").value(
					contains("COMENTARIO_ADICIONADO", "TAREFA_MOVIDA", "TAREFA_ATUALIZADA", "TAREFA_CRIADA")))
			.andExpect(jsonPath("$[0].usuario.nome").value("Gil"))
			.andExpect(jsonPath("$[0].mudancas[0].novo").value("Bora"))
			.andExpect(jsonPath("$[1].mudancas[0].campo").value("coluna"))
			.andExpect(jsonPath("$[1].mudancas[0].anterior").value("A fazer"))
			.andExpect(jsonPath("$[1].mudancas[0].novo").value("Em andamento"))
			.andExpect(jsonPath("$[2].usuario.nome").value("Cora"))
			.andExpect(jsonPath("$[2].referencia").value("Login social"))
			.andExpect(jsonPath("$[2].mudancas[*].campo").value(
					contains("titulo", "descricao", "responsavel", "prioridade", "prazo")))
			.andExpect(jsonPath("$[2].mudancas[0].anterior").value("Login"))
			.andExpect(jsonPath("$[2].mudancas[0].novo").value("Login social"))
			.andExpect(jsonPath("$[2].mudancas[2].novo").value("Cora"))
			.andExpect(jsonPath("$[2].mudancas[3].anterior").value("MEDIA"))
			.andExpect(jsonPath("$[2].mudancas[4].novo").value("2026-12-20"))
			.andExpect(jsonPath("$[3].mudancas[0].novo").value("A fazer"));

		get(estranho, "/api/tarefas/{id}/historico", t).andExpect(status().isNotFound());
	}

	@Test
	void historicoDoProjetoGuardaAteOQueFoiExcluido() throws Exception {
		long t = id(post(colaborador, "/api/colunas/{id}/tarefas", "{\"titulo\":\"Temporária\"}", aFazer), "$.id");
		delete(colaborador, "/api/tarefas/{id}", t).andExpect(status().isNoContent());
		put(gestor, "/api/quadros/{id}", "{\"nome\":\"Sprint 2\"}", quadro).andExpect(status().isOk());
		patch(gestor, "/api/projetos/{id}/membros/{u}", "{\"papel\":\"GESTOR\"}", projeto, colaborador.id())
			.andExpect(status().isOk());

		get(colaborador, "/api/projetos/{id}/historico?size=3", projeto)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElementos").value(7))
			.andExpect(jsonPath("$.totalPaginas").value(3))
			.andExpect(jsonPath("$.conteudo[*].acao").value(
					contains("PAPEL_ALTERADO", "QUADRO_RENOMEADO", "TAREFA_EXCLUIDA")))
			.andExpect(jsonPath("$.conteudo[0].referencia").value("Cora"))
			.andExpect(jsonPath("$.conteudo[0].mudancas[0].anterior").value("COLABORADOR"))
			.andExpect(jsonPath("$.conteudo[0].mudancas[0].novo").value("GESTOR"))
			.andExpect(jsonPath("$.conteudo[1].mudancas[0].novo").value("Sprint 2"))
			.andExpect(jsonPath("$.conteudo[2].tarefaId").value(t))
			.andExpect(jsonPath("$.conteudo[2].referencia").value("Temporária"));

		get(gestor, "/api/projetos/{id}/historico?page=2&size=3", projeto)
			.andExpect(jsonPath("$.conteudo[*].acao").value(contains("PROJETO_CRIADO")));

		get(estranho, "/api/projetos/{id}/historico", projeto).andExpect(status().isNotFound());
	}

}
