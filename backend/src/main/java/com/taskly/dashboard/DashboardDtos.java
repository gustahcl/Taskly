package com.taskly.dashboard;

import java.time.LocalDate;
import java.util.List;

import com.taskly.tarefa.Prioridade;

/** Respostas do dashboard. */
public final class DashboardDtos {

	private DashboardDtos() {
	}

	/**
	 * Indicadores dos projetos visíveis ao usuário (ou de um projeto só). As horas respeitam o período;
	 * tarefas por status e atrasadas refletem a situação atual dos quadros.
	 */
	public record Dashboard(LocalDate inicio, LocalDate fim, Long projetoId, Resumo resumo,
			List<TarefasPorStatus> tarefasPorStatus, List<HorasPorProjeto> horasPorProjeto, List<HorasNoDia> horasPorDia,
			List<TarefaAtrasada> atrasadas) {
	}

	public record Resumo(int projetos, long tarefas, long concluidas, long atrasadas, long minutosNoPeriodo) {
	}

	/** O "status" é o nome da coluna do kanban; colunas homônimas de quadros diferentes são somadas. */
	public record TarefasPorStatus(String status, long quantidade) {
	}

	public record HorasPorProjeto(Long projetoId, String nome, String cliente, long minutos) {
	}

	public record HorasNoDia(LocalDate data, long minutos) {
	}

	public record TarefaAtrasada(Long id, String titulo, LocalDate prazo, long diasDeAtraso, Prioridade prioridade,
			String coluna, Long quadroId, Long projetoId, String projetoNome, String responsavel) {
	}

}
