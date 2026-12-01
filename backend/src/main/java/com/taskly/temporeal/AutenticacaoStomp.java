package com.taskly.temporeal;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.taskly.common.UsuarioLogado;
import com.taskly.quadro.QuadroService;

/**
 * Segurança das conexões STOMP. O navegador não manda o header Authorization no handshake do WebSocket,
 * então o access token vem no frame CONNECT e é validado aqui, com o mesmo decoder da API REST.
 * Depois disso, cada SUBSCRIBE só é aceito para o canal de um quadro que o usuário enxerga.
 * O cliente apenas escuta: frames SEND são recusados.
 */
@Component
class AutenticacaoStomp implements ChannelInterceptor {

	private static final Pattern CANAL_QUADRO = Pattern.compile("^" + Pattern.quote(EventoQuadro.TOPICO_QUADROS) + "(\\d+)$");
	private static final String PREFIXO_BEARER = "Bearer ";

	private final JwtDecoder jwtDecoder;
	private final QuadroService quadroService;

	AutenticacaoStomp(JwtDecoder jwtDecoder, QuadroService quadroService) {
		this.jwtDecoder = jwtDecoder;
		this.quadroService = quadroService;
	}

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor stomp = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
		if (stomp == null || stomp.getCommand() == null) {
			return message; // heartbeats
		}
		switch (stomp.getCommand()) {
			case CONNECT, STOMP -> stomp.setUser(new JwtAuthenticationToken(autenticar(stomp)));
			case SUBSCRIBE -> autorizarAssinatura(stomp);
			case SEND -> throw new MessageDeliveryException("O canal é somente leitura");
			default -> {
			}
		}
		return message;
	}

	private Jwt autenticar(StompHeaderAccessor stomp) {
		String header = stomp.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(PREFIXO_BEARER)) {
			throw new MessageDeliveryException("Access token ausente");
		}
		try {
			return jwtDecoder.decode(header.substring(PREFIXO_BEARER.length()));
		}
		catch (JwtException e) {
			throw new MessageDeliveryException("Access token inválido ou expirado");
		}
	}

	private void autorizarAssinatura(StompHeaderAccessor stomp) {
		if (!(stomp.getUser() instanceof JwtAuthenticationToken autenticacao)) {
			throw new MessageDeliveryException("Conexão não autenticada");
		}
		Matcher canal = CANAL_QUADRO.matcher(String.valueOf(stomp.getDestination()));
		if (!canal.matches()) {
			throw new MessageDeliveryException("Canal desconhecido");
		}
		try {
			// Lança 404 de negócio se o quadro não existe ou o usuário não participa do projeto.
			quadroService.buscarVisivel(Long.valueOf(canal.group(1)), UsuarioLogado.de(autenticacao.getToken()));
		}
		catch (RuntimeException e) {
			throw new MessageDeliveryException("Quadro não encontrado");
		}
	}

}
