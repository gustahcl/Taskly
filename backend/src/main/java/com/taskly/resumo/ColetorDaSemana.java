package com.taskly.resumo;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.taskly.apontamento.ApontamentoRepository;
import com.taskly.apontamento.HorasProperties;
import com.taskly.common.UsuarioLogado;
import com.taskly.dashboard.DashboardDtos.TarefasPorStatus;
import com.taskly.historico.Acao;
import com.taskly.historico.Alteracao;
import com.taskly.historico.AlteracaoRepository;
import com.taskly.projeto.Projeto;
import com.taskly.projeto.ProjetoService;
import com.taskly.resumo.ResumoDtos.DadosDaSemana;
import com.taskly.resumo.ResumoDtos.HorasDaPessoa;
import com.taskly.resumo.ResumoDtos.TarefaAtrasada;
import com.taskly.resumo.ResumoDtos.TarefaConcluida;
import com.taskly.tarefa.Tarefa;
import com.taskly.tarefa.TarefaRepository;
import com.taskly.usuario.Usuario;

/**
 * Reúne os números da semana de um projeto. Uma tarefa conta como concluída na semana quando foi movida para a
 * última coluna do quadro dentro do período e ainda está lá (o momento vem do histórico de alterações).
 */
@Component
class ColetorDaSemana {

	/** A semana são os últimos 7 dias, contando hoje. */
	static final int DIAS = 7;

	private final ProjetoService projetoService;
	private final TarefaRepository tarefaRepository;
	private final AlteracaoRepository alteracaoRepository;
	private final ApontamentoRepository apontamentoRepository;
	private final HorasProperties horasProperties;
	private final Clock clock;

	ColetorDaSemana(ProjetoService projetoService, TarefaRepository tarefaRepository,
			AlteracaoRepository alteracaoRepository, ApontamentoRepository apontamentoRepository,
			HorasProperties horasProperties, Clock clock) {
		this.projetoService = projetoService;
		this.tarefaRepository = tarefaRepository;
		this.alteracaoRepository = alteracaoRepository;
		this.apontamentoRepository = apontamentoRepository;
		this.horasProperties = horasProperties;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	DadosDaSemana coletar(Long projetoId, UsuarioLogado usuario) {
		Projeto projeto = projetoService.buscarVisivel(projetoId, usuario);
		ZoneId fuso = horasProperties.fuso();
		LocalDate hoje = LocalDate.ofInstant(clock.instant(), fuso);
		LocalDate inicio = hoje.minusDays(DIAS - 1L);
		Instant desde = inicio.atStartOfDay(fuso).toInstant();
		Instant ate = hoje.plusDays(1).atStartOfDay(fuso).toInstant();
		List<Long> projetos = List.of(projetoId);

		List<TarefasPorStatus> porStatus = tarefaRepository.porStatus(projetos).stream()
			.map(s -> new TarefasPorStatus(s.getStatus(), s.getQuantidade()))
			.toList();
		int criadas = Math.toIntExact(alteracaoRepository.contarNoPeriodo(projetoId, Acao.TAREFA_CRIADA, desde, ate));
		List<TarefaAtrasada> atrasadas = tarefaRepository.atrasadas(projetos, hoje).stream()
			.map(t -> new TarefaAtrasada(t.getId(), t.getTitulo(), t.getPrazo(),
					ChronoUnit.DAYS.between(t.getPrazo(), hoje), t.getPrioridade(), t.getColuna().getNome(),
					nome(t.getResponsavel())))
			.toList();

		Map<String, Long> horasPorPessoa = new LinkedHashMap<>();
		apontamentoRepository.consolidado(inicio, hoje, projetos)
			.forEach(h -> horasPorPessoa.merge(h.getUsuarioNome(), h.getMinutos(), Long::sum));
		List<HorasDaPessoa> horas = horasPorPessoa.entrySet().stream()
			.map(e -> new HorasDaPessoa(e.getKey(), e.getValue()))
			.sorted(Comparator.comparingLong(HorasDaPessoa::minutos).reversed().thenComparing(HorasDaPessoa::nome))
			.toList();

		return new DadosDaSemana(projetoId, projeto.getNome(), projeto.getCliente(), inicio, hoje, porStatus, criadas,
				concluidas(projetoId, desde, ate, fuso), atrasadas,
				horas.stream().mapToLong(HorasDaPessoa::minutos).sum(), horas);
	}

	private List<TarefaConcluida> concluidas(Long projetoId, Instant desde, Instant ate, ZoneId fuso) {
		Map<Long, Tarefa> naUltimaColuna = tarefaRepository.concluidasDoProjeto(projetoId).stream()
			.collect(Collectors.toMap(Tarefa::getId, Function.identity()));
		if (naUltimaColuna.isEmpty()) {
			return List.of();
		}
		// Percorre as movimentações em ordem: se a tarefa entrou e saiu da coluna final, vale a última entrada.
		Map<Long, Instant> concluidaEm = new HashMap<>();
		for (Alteracao a : alteracaoRepository.doProjetoNoPeriodo(projetoId, Acao.TAREFA_MOVIDA, desde, ate)) {
			Tarefa tarefa = naUltimaColuna.get(a.getTarefaId());
			if (tarefa != null && entrouNaColuna(a, tarefa.getColuna().getNome())) {
				concluidaEm.put(tarefa.getId(), a.getCriadoEm());
			}
		}
		return concluidaEm.entrySet().stream()
			.sorted(Map.Entry.<Long, Instant>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
			.map(e -> {
				Tarefa t = naUltimaColuna.get(e.getKey());
				return new TarefaConcluida(t.getId(), t.getTitulo(), nome(t.getResponsavel()),
						LocalDate.ofInstant(e.getValue(), fuso));
			})
			.toList();
	}

	private static boolean entrouNaColuna(Alteracao a, String coluna) {
		return a.getMudancas().stream()
			.anyMatch(m -> "coluna".equals(m.getCampo()) && Objects.equals(m.getNovo(), coluna));
	}

	private static String nome(Usuario usuario) {
		return usuario != null ? usuario.getNome() : null;
	}

}
