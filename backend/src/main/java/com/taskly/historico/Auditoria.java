package com.taskly.historico;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.taskly.common.UsuarioLogado;
import com.taskly.projeto.Projeto;
import com.taskly.usuario.UsuarioRepository;

/**
 * Grava os registros do histórico. Roda dentro da transação de quem chama: se a alteração for desfeita,
 * o registro também é.
 */
@Component
public class Auditoria {

	private final AlteracaoRepository alteracaoRepository;
	private final UsuarioRepository usuarioRepository;

	public Auditoria(AlteracaoRepository alteracaoRepository, UsuarioRepository usuarioRepository) {
		this.alteracaoRepository = alteracaoRepository;
		this.usuarioRepository = usuarioRepository;
	}

	/** Ação sobre o projeto (ou sobre um quadro ou membro dele). */
	@Transactional(propagation = Propagation.MANDATORY)
	public void registrar(Projeto projeto, UsuarioLogado usuario, Acao acao, String referencia,
			List<Mudanca> mudancas) {
		gravar(projeto, null, usuario, acao, referencia, mudancas);
	}

	/** Ação sobre uma tarefa do projeto. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void registrarTarefa(Projeto projeto, Long tarefaId, String titulo, UsuarioLogado usuario, Acao acao,
			List<Mudanca> mudancas) {
		gravar(projeto, tarefaId, usuario, acao, titulo, mudancas);
	}

	private void gravar(Projeto projeto, Long tarefaId, UsuarioLogado usuario, Acao acao, String referencia,
			List<Mudanca> mudancas) {
		alteracaoRepository.save(new Alteracao(projeto, tarefaId, usuarioRepository.getReferenceById(usuario.id()),
				acao, referencia, mudancas));
	}

}
