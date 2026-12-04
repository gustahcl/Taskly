package com.taskly.resumo;

import java.time.Clock;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.taskly.common.UsuarioLogado;
import com.taskly.resumo.ResumoDtos.DadosDaSemana;
import com.taskly.resumo.ResumoDtos.ResumoSemanal;

/** Resumo dos últimos 7 dias de um projeto, visível a todos os membros. */
@RestController
@RequestMapping("/api/projetos/{id}/resumo-semanal")
public class ResumoSemanalController {

	private final ColetorDaSemana coletor;
	private final GeradorDeResumo gerador;
	private final Clock clock;

	ResumoSemanalController(ColetorDaSemana coletor, GeradorDeResumo gerador, Clock clock) {
		this.coletor = coletor;
		this.gerador = gerador;
		this.clock = clock;
	}

	/** Só os números (tarefas concluídas, atrasadas, horas), sem chamar a IA. */
	@GetMapping("/dados")
	public DadosDaSemana dados(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return coletor.coletar(id, UsuarioLogado.de(jwt));
	}

	/**
	 * Gera o texto do resumo. A chamada à IA acontece fora da transação do banco, já que pode levar alguns
	 * segundos. Responde 503 se a IA não estiver configurada ou falhar.
	 */
	@PostMapping
	public ResumoSemanal gerar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		DadosDaSemana dados = coletor.coletar(id, UsuarioLogado.de(jwt));
		return new ResumoSemanal(dados, gerador.gerar(dados), clock.instant());
	}

}
