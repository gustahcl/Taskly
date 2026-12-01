package com.taskly.temporeal;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Repassa os eventos dos quadros para o broker STOMP. Só envia depois do commit: quem receber o aviso
 * e buscar o quadro já encontra a alteração gravada (e um rollback não gera aviso nenhum).
 */
@Component
class PublicadorEventos {

	private final SimpMessagingTemplate mensagens;

	PublicadorEventos(SimpMessagingTemplate mensagens) {
		this.mensagens = mensagens;
	}

	@TransactionalEventListener
	void publicar(EventoQuadro evento) {
		mensagens.convertAndSend(evento.destino(), evento);
	}

}
