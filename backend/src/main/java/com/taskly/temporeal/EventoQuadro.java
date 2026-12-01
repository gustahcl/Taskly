package com.taskly.temporeal;

/**
 * Aviso de que algo mudou num quadro, enviado a quem está com ele aberto.
 * Leva só identificadores: quem recebe busca o quadro de novo pela API, que já aplica as permissões.
 *
 * @param tarefaId tarefa afetada, ou {@code null} quando a mudança é no quadro ou nas colunas
 * @param usuarioId quem fez a alteração
 */
public record EventoQuadro(Tipo tipo, Long quadroId, Long tarefaId, Long usuarioId) {

	/** Prefixo do canal STOMP de cada quadro: {@code /topic/quadros/{id}}. */
	public static final String TOPICO_QUADROS = "/topic/quadros/";

	public enum Tipo {
		TAREFA_CRIADA,
		TAREFA_ATUALIZADA,
		TAREFA_MOVIDA,
		TAREFA_EXCLUIDA,
		COMENTARIOS_ALTERADOS,
		QUADRO_ALTERADO,
		QUADRO_EXCLUIDO
	}

	public static EventoQuadro daTarefa(Tipo tipo, Long quadroId, Long tarefaId, Long usuarioId) {
		return new EventoQuadro(tipo, quadroId, tarefaId, usuarioId);
	}

	public static EventoQuadro doQuadro(Tipo tipo, Long quadroId, Long usuarioId) {
		return new EventoQuadro(tipo, quadroId, null, usuarioId);
	}

	/** Canal STOMP em que os eventos do quadro são publicados. */
	public String destino() {
		return TOPICO_QUADROS + quadroId;
	}

}
