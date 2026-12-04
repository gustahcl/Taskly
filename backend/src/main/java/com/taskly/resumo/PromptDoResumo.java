package com.taskly.resumo;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

import com.taskly.resumo.ResumoDtos.DadosDaSemana;
import com.taskly.resumo.ResumoDtos.TarefaAtrasada;
import com.taskly.resumo.ResumoDtos.TarefaConcluida;

/** Instruções e dados enviados ao modelo para escrever o resumo semanal. */
final class PromptDoResumo {

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	/** Quantos itens de cada lista vão para o modelo; o total sempre vai junto. */
	static final int MAX_ITENS = 30;

	static final String INSTRUCOES = """
			Você escreve o resumo semanal de um projeto para a equipe e para o gestor, que vão ler em poucos minutos.
			Use somente os dados fornecidos: não invente tarefas, pessoas, números nem causas. Se uma informação \
			não estiver nos dados, não fale dela.

			Escreva em português do Brasil, em Markdown, com no máximo 250 palavras, nesta estrutura:
			- um parágrafo curto de visão geral da semana, sem título;
			- "### Entregas": o que foi concluído (se nada foi, diga isso em uma frase);
			- "### Pontos de atenção": tarefas atrasadas, priorizando as de prioridade mais alta e as mais atrasadas, \
			e qualquer desequilíbrio que os números mostrem (ex.: muitas tarefas paradas numa coluna, horas \
			concentradas numa só pessoa). Se não houver, diga que não há pontos de atenção;
			- "### Horas": total da semana e a divisão por pessoa, em horas e minutos (ex.: 5h30).

			Tom objetivo e neutro, sem julgar pessoas. Não repita a lista de dados inteira: destaque o que importa.""";

	private PromptDoResumo() {
	}

	static String dados(DadosDaSemana d) {
		StringBuilder s = new StringBuilder();
		s.append("Projeto: ").append(d.projeto());
		if (d.cliente() != null && !d.cliente().isBlank()) {
			s.append(" (cliente: ").append(d.cliente()).append(')');
		}
		s.append("\nPeríodo: ").append(DATA.format(d.inicio())).append(" a ").append(DATA.format(d.fim()));
		s.append("\nTarefas criadas no período: ").append(d.tarefasCriadas());

		s.append("\n\nTarefas por coluna do kanban (situação atual):");
		lista(s, d.tarefasPorStatus(), t -> t.status() + ": " + t.quantidade(), "nenhuma tarefa no projeto");

		s.append("\n\nConcluídas no período (").append(d.concluidas().size()).append("):");
		lista(s, d.concluidas(), PromptDoResumo::concluida, "nenhuma");

		s.append("\n\nAtrasadas agora (").append(d.atrasadas().size()).append("):");
		lista(s, d.atrasadas(), PromptDoResumo::atrasada, "nenhuma");

		s.append("\n\nHoras apontadas no período: ").append(horas(d.minutos()));
		lista(s, d.horasPorPessoa(), h -> h.nome() + ": " + horas(h.minutos()),
				"ninguém apontou horas");
		return s.toString();
	}

	private static <T> void lista(StringBuilder s, List<T> itens, Function<T, String> formato,
			String vazio) {
		if (itens.isEmpty()) {
			s.append("\n- ").append(vazio);
			return;
		}
		itens.stream().limit(MAX_ITENS).forEach(i -> s.append("\n- ").append(formato.apply(i)));
		if (itens.size() > MAX_ITENS) {
			s.append("\n- … e mais ").append(itens.size() - MAX_ITENS);
		}
	}

	private static String concluida(TarefaConcluida t) {
		return "\"" + t.titulo() + "\"" + responsavel(t.responsavel()) + ", em " + DATA.format(t.concluidaEm());
	}

	private static String atrasada(TarefaAtrasada t) {
		return "\"%s\"%s, prioridade %s, prazo %s (%d dia%s de atraso), na coluna \"%s\"".formatted(t.titulo(),
				responsavel(t.responsavel()), t.prioridade(), DATA.format(t.prazo()), t.diasDeAtraso(),
				t.diasDeAtraso() == 1 ? "" : "s", t.coluna());
	}

	private static String responsavel(String nome) {
		return nome == null ? " (sem responsável)" : " (responsável: " + nome + ")";
	}

	static String horas(long minutos) {
		long h = minutos / 60;
		long m = minutos % 60;
		return m == 0 ? h + "h" : "%dh%02d".formatted(h, m);
	}

}
