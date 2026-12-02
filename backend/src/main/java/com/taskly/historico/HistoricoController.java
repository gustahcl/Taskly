package com.taskly.historico;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.taskly.common.PaginaResponse;
import com.taskly.common.UsuarioLogado;
import com.taskly.historico.HistoricoDtos.AlteracaoResponse;

/** Histórico de alterações (auditoria) de uma tarefa ou de um projeto inteiro, do mais recente ao mais antigo. */
@RestController
@RequestMapping("/api")
public class HistoricoController {

	private final HistoricoService historicoService;

	public HistoricoController(HistoricoService historicoService) {
		this.historicoService = historicoService;
	}

	@GetMapping("/tarefas/{id}/historico")
	public List<AlteracaoResponse> daTarefa(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return historicoService.daTarefa(id, UsuarioLogado.de(jwt));
	}

	/** Paginado; a ordem é sempre da alteração mais recente para a mais antiga. */
	@GetMapping("/projetos/{id}/historico")
	public PaginaResponse<AlteracaoResponse> doProjeto(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@PageableDefault(size = 20) Pageable pageable) {
		return PaginaResponse.de(historicoService.doProjeto(id, UsuarioLogado.de(jwt), pageable), Function.identity());
	}

}
