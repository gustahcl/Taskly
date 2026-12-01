package com.taskly.temporeal;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP sobre WebSocket em {@code /api/ws}, com o broker simples em memória em {@code /topic}.
 * O endpoint fica sob {@code /api} para passar pelos mesmos proxies do front (ng serve e Nginx).
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	public static final String ENDPOINT = "/api/ws";

	/** Intervalo dos heartbeats nos dois sentidos: derruba conexões mortas e permite ao cliente reconectar. */
	private static final long HEARTBEAT_MS = 10_000;

	private final AutenticacaoStomp autenticacao;
	private final TaskScheduler agendador;

	/** O agendador é o do próprio broker; {@code @Lazy} evita o ciclo, já que ele nasce desta configuração. */
	public WebSocketConfig(AutenticacaoStomp autenticacao,
			@Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler agendador) {
		this.autenticacao = autenticacao;
		this.agendador = agendador;
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		// A autenticação é pelo token no frame CONNECT, não por cookie; por isso aceitar qualquer origem
		// não abre espaço para sequestro de sessão entre sites.
		registry.addEndpoint(ENDPOINT).setAllowedOriginPatterns("*");
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/topic")
			.setHeartbeatValue(new long[] { HEARTBEAT_MS, HEARTBEAT_MS })
			.setTaskScheduler(agendador);
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(autenticacao);
	}

}
