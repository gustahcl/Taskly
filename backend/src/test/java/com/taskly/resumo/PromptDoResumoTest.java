package com.taskly.resumo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.taskly.dashboard.DashboardDtos.TarefasPorStatus;
import com.taskly.resumo.ResumoDtos.DadosDaSemana;
import com.taskly.resumo.ResumoDtos.HorasDaPessoa;
import com.taskly.resumo.ResumoDtos.TarefaAtrasada;
import com.taskly.resumo.ResumoDtos.TarefaConcluida;
import com.taskly.tarefa.Prioridade;

class PromptDoResumoTest {

	private static final LocalDate INICIO = LocalDate.of(2026, 11, 28);
	private static final LocalDate FIM = LocalDate.of(2026, 12, 4);

	@Test
	void descreveOsDadosDaSemana() {
		var dados = new DadosDaSemana(1L, "Portal", "ACME", INICIO, FIM,
				List.of(new TarefasPorStatus("A fazer", 3), new TarefasPorStatus("Concluído", 2)), 4,
				List.of(new TarefaConcluida(10L, "Deploy", "Cora", FIM)),
				List.of(new TarefaAtrasada(11L, "Login", FIM.minusDays(1), 1, Prioridade.ALTA, "A fazer", null)),
				150, List.of(new HorasDaPessoa("Cora", 90), new HorasDaPessoa("Gil", 60)));

		assertThat(PromptDoResumo.dados(dados)).isEqualTo("""
				Projeto: Portal (cliente: ACME)
				Período: 28/11/2026 a 04/12/2026
				Tarefas criadas no período: 4

				Tarefas por coluna do kanban (situação atual):
				- A fazer: 3
				- Concluído: 2

				Concluídas no período (1):
				- "Deploy" (responsável: Cora), em 04/12/2026

				Atrasadas agora (1):
				- "Login" (sem responsável), prioridade ALTA, prazo 03/12/2026 (1 dia de atraso), na coluna "A fazer"

				Horas apontadas no período: 2h30
				- Cora: 1h30
				- Gil: 1h""");
	}

	@Test
	void semanaVaziaDizIssoExplicitamente() {
		var dados = new DadosDaSemana(1L, "Portal", " ", INICIO, FIM, List.of(), 0, List.of(), List.of(), 0,
				List.of());

		assertThat(PromptDoResumo.dados(dados))
			.startsWith("Projeto: Portal\n")
			.contains("- nenhuma tarefa no projeto", "Concluídas no período (0):\n- nenhuma",
					"Horas apontadas no período: 0h\n- ninguém apontou horas");
	}

	@Test
	void listasLongasSaoCortadasComOTotal() {
		List<TarefaConcluida> muitas = IntStream.rangeClosed(1, PromptDoResumo.MAX_ITENS + 5)
			.mapToObj(i -> new TarefaConcluida((long) i, "T" + i, null, FIM))
			.toList();
		var dados = new DadosDaSemana(1L, "Portal", null, INICIO, FIM, List.of(), 0, muitas, List.of(), 0, List.of());

		String texto = PromptDoResumo.dados(dados);

		assertThat(texto).contains("Concluídas no período (35):", "\"T30\"", "- … e mais 5").doesNotContain("\"T31\"");
	}

}
