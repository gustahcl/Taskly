package com.taskly.historico;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.taskly.common.UsuarioLogado;
import com.taskly.historico.HistoricoDtos.AlteracaoResponse;
import com.taskly.projeto.ProjetoService;
import com.taskly.tarefa.TarefaService;

/** Consulta do histórico. Quem enxerga a tarefa (ou o projeto) enxerga o histórico dela. */
@Service
public class HistoricoService {

	private final AlteracaoRepository alteracaoRepository;
	private final TarefaService tarefaService;
	private final ProjetoService projetoService;

	public HistoricoService(AlteracaoRepository alteracaoRepository, TarefaService tarefaService,
			ProjetoService projetoService) {
		this.alteracaoRepository = alteracaoRepository;
		this.tarefaService = tarefaService;
		this.projetoService = projetoService;
	}

	@Transactional(readOnly = true)
	public List<AlteracaoResponse> daTarefa(Long tarefaId, UsuarioLogado usuario) {
		tarefaService.buscarVisivel(tarefaId, usuario);
		return alteracaoRepository.daTarefa(tarefaId).stream().map(AlteracaoResponse::de).toList();
	}

	@Transactional(readOnly = true)
	public Page<AlteracaoResponse> doProjeto(Long projetoId, UsuarioLogado usuario, Pageable pageable) {
		projetoService.buscarVisivel(projetoId, usuario);
		// A ordem é fixa (mais recente primeiro); uma ordenação pedida pelo cliente é ignorada.
		Pageable pagina = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
		return alteracaoRepository.doProjeto(projetoId, pagina).map(AlteracaoResponse::de);
	}

}
