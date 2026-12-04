package com.taskly.resumo;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.taskly.dashboard.DashboardDtos.TarefasPorStatus;
import com.taskly.tarefa.Prioridade;

/** Dados e resposta do resumo semanal de um projeto. */
public final class ResumoDtos {

	private ResumoDtos() {
	}

	/**
	 * O que aconteceu no projeto nos últimos 7 dias (de {@code inicio} a {@code fim}, hoje incluído).
	 * Concluídas são as tarefas que chegaram à última coluna do quadro no período e continuam lá; atrasadas e
	 * tarefas por status refletem a situação atual.
	 */
	public record DadosDaSemana(Long projetoId, String projeto, String cliente, LocalDate inicio, LocalDate fim,
			List<TarefasPorStatus> tarefasPorStatus, int tarefasCriadas, List<TarefaConcluida> concluidas,
			List<TarefaAtrasada> atrasadas, long minutos, List<HorasDaPessoa> horasPorPessoa) {
	}

	public record TarefaConcluida(Long id, String titulo, String responsavel, LocalDate concluidaEm) {
	}

	public record TarefaAtrasada(Long id, String titulo, LocalDate prazo, long diasDeAtraso, Prioridade prioridade,
			String coluna, String responsavel) {
	}

	public record HorasDaPessoa(String nome, long minutos) {
	}

	/** O texto gerado (em Markdown) junto com os dados que o originaram. */
	public record ResumoSemanal(DadosDaSemana dados, String texto, Instant geradoEm) {
	}

}
