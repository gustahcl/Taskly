package com.taskly.historico;

import java.time.Instant;
import java.util.List;

import com.taskly.usuario.UsuarioResumo;

/** Objetos de saída do histórico. */
public final class HistoricoDtos {

	private HistoricoDtos() {
	}

	public record MudancaResponse(String campo, String anterior, String novo) {

		static MudancaResponse de(Mudanca mudanca) {
			return new MudancaResponse(mudanca.getCampo(), mudanca.getAnterior(), mudanca.getNovo());
		}

	}

	/**
	 * Um item da linha do tempo.
	 *
	 * @param usuario quem fez a alteração ({@code null} se a conta foi removida)
	 * @param tarefaId tarefa afetada, ou {@code null} quando a ação é no projeto, num quadro ou num membro
	 * @param referencia nome do alvo no momento da ação (título da tarefa, nome do quadro ou do membro)
	 */
	public record AlteracaoResponse(Long id, Acao acao, UsuarioResumo usuario, Long tarefaId, String referencia,
			List<MudancaResponse> mudancas, Instant criadoEm) {

		static AlteracaoResponse de(Alteracao alteracao) {
			UsuarioResumo usuario = alteracao.getUsuario() == null ? null : UsuarioResumo.de(alteracao.getUsuario());
			return new AlteracaoResponse(alteracao.getId(), alteracao.getAcao(), usuario, alteracao.getTarefaId(),
					alteracao.getReferencia(), alteracao.getMudancas().stream().map(MudancaResponse::de).toList(),
					alteracao.getCriadoEm());
		}

	}

}
