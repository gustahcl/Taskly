package com.taskly.dashboard;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.taskly.apontamento.ApontamentoRepository;
import com.taskly.apontamento.ApontamentoRepository.HorasPorDia;
import com.taskly.apontamento.ApontamentoRepository.HorasPorProjetoEPessoa;
import com.taskly.apontamento.HorasProperties;
import com.taskly.common.Periodo;
import com.taskly.common.UsuarioLogado;
import com.taskly.dashboard.DashboardDtos.Dashboard;
import com.taskly.dashboard.DashboardDtos.HorasNoDia;
import com.taskly.dashboard.DashboardDtos.HorasPorProjeto;
import com.taskly.dashboard.DashboardDtos.Resumo;
import com.taskly.dashboard.DashboardDtos.TarefaAtrasada;
import com.taskly.dashboard.DashboardDtos.TarefasPorStatus;
import com.taskly.projeto.Projeto;
import com.taskly.projeto.ProjetoRepository;
import com.taskly.projeto.ProjetoService;
import com.taskly.quadro.Quadro;
import com.taskly.tarefa.Tarefa;
import com.taskly.tarefa.TarefaRepository;

/**
 * Indicadores para o dashboard. O escopo são os projetos que o usuário pode ver (ADMIN: todos; demais: os de que
 * é membro), ou só o projeto filtrado. Uma tarefa conta como concluída quando está na última coluna do seu quadro,
 * e como atrasada quando o prazo já passou e ela ainda não chegou lá.
 */
@Service
public class DashboardService {

	/** Período padrão: os últimos 30 dias, contando hoje. */
	static final int DIAS_PADRAO = 30;

	/** Quantas tarefas atrasadas a lista do dashboard mostra (o total vai no resumo). */
	static final int MAX_ATRASADAS = 10;

	private final ProjetoService projetoService;
	private final ProjetoRepository projetoRepository;
	private final TarefaRepository tarefaRepository;
	private final ApontamentoRepository apontamentoRepository;
	private final HorasProperties horasProperties;
	private final Clock clock;

	public DashboardService(ProjetoService projetoService, ProjetoRepository projetoRepository,
			TarefaRepository tarefaRepository, ApontamentoRepository apontamentoRepository,
			HorasProperties horasProperties, Clock clock) {
		this.projetoService = projetoService;
		this.projetoRepository = projetoRepository;
		this.tarefaRepository = tarefaRepository;
		this.apontamentoRepository = apontamentoRepository;
		this.horasProperties = horasProperties;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Dashboard gerar(UsuarioLogado usuario, LocalDate inicio, LocalDate fim, Long projetoId) {
		LocalDate hoje = LocalDate.ofInstant(clock.instant(), horasProperties.fuso());
		Periodo periodo = Periodo.de(inicio, fim, new Periodo(hoje.minusDays(DIAS_PADRAO - 1L), hoje));
		List<Long> projetos = projetosVisiveis(usuario, projetoId);
		if (projetos.isEmpty()) {
			return new Dashboard(periodo.inicio(), periodo.fim(), projetoId, new Resumo(0, 0, 0, 0, 0), List.of(),
					List.of(), horasPorDia(periodo, List.of()), List.of());
		}

		List<TarefasPorStatus> porStatus = tarefaRepository.porStatus(projetos).stream()
			.map(s -> new TarefasPorStatus(s.getStatus(), s.getQuantidade()))
			.toList();
		long totalTarefas = porStatus.stream().mapToLong(TarefasPorStatus::quantidade).sum();
		List<Tarefa> atrasadas = tarefaRepository.atrasadas(projetos, hoje);
		List<HorasPorProjeto> porProjeto = horasPorProjeto(
				apontamentoRepository.consolidado(periodo.inicio(), periodo.fim(), projetos));
		long minutos = porProjeto.stream().mapToLong(HorasPorProjeto::minutos).sum();

		Resumo resumo = new Resumo(projetos.size(), totalTarefas, tarefaRepository.concluidas(projetos),
				atrasadas.size(), minutos);
		return new Dashboard(periodo.inicio(), periodo.fim(), projetoId, resumo, porStatus, porProjeto,
				horasPorDia(periodo, apontamentoRepository.porDia(periodo.inicio(), periodo.fim(), projetos)),
				atrasadas.stream().limit(MAX_ATRASADAS).map(t -> atrasada(t, hoje)).toList());
	}

	private List<Long> projetosVisiveis(UsuarioLogado usuario, Long projetoId) {
		if (projetoId != null) {
			projetoService.buscarVisivel(projetoId, usuario);
			return List.of(projetoId);
		}
		return usuario.admin() ? projetoRepository.todosOsIds() : projetoRepository.comMembro(usuario.id());
	}

	private static List<HorasPorProjeto> horasPorProjeto(List<HorasPorProjetoEPessoa> linhas) {
		Map<Long, HorasPorProjeto> porProjeto = new LinkedHashMap<>();
		for (HorasPorProjetoEPessoa l : linhas) {
			porProjeto.merge(l.getProjetoId(),
					new HorasPorProjeto(l.getProjetoId(), l.getProjetoNome(), l.getCliente(), l.getMinutos()),
					(a, b) -> new HorasPorProjeto(a.projetoId(), a.nome(), a.cliente(), a.minutos() + b.minutos()));
		}
		return porProjeto.values().stream()
			.sorted(Comparator.comparingLong(HorasPorProjeto::minutos).reversed().thenComparing(HorasPorProjeto::nome))
			.toList();
	}

	/** Um ponto por dia do período, com zero nos dias sem apontamento (para o gráfico de linha). */
	private static List<HorasNoDia> horasPorDia(Periodo periodo, List<HorasPorDia> totais) {
		Map<LocalDate, Long> porDia = new LinkedHashMap<>();
		periodo.dias().forEach(dia -> porDia.put(dia, 0L));
		totais.forEach(t -> porDia.put(t.getData(), t.getMinutos()));
		return porDia.entrySet().stream().map(e -> new HorasNoDia(e.getKey(), e.getValue())).toList();
	}

	private static TarefaAtrasada atrasada(Tarefa t, LocalDate hoje) {
		Quadro quadro = t.getColuna().getQuadro();
		Projeto projeto = quadro.getProjeto();
		return new TarefaAtrasada(t.getId(), t.getTitulo(), t.getPrazo(), ChronoUnit.DAYS.between(t.getPrazo(), hoje),
				t.getPrioridade(), t.getColuna().getNome(), quadro.getId(), projeto.getId(), projeto.getNome(),
				t.getResponsavel() != null ? t.getResponsavel().getNome() : null);
	}

}
