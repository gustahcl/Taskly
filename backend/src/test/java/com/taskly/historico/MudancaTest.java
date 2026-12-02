package com.taskly.historico;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.taskly.historico.Mudanca.Diferencas;
import com.taskly.tarefa.Prioridade;

class MudancaTest {

	@Test
	void diferencasIgnoraCamposIguaisEConverteValoresEmTexto() {
		Diferencas diferencas = new Diferencas()
			.campo("titulo", "A", "A")
			.campo("prioridade", Prioridade.MEDIA, Prioridade.ALTA)
			.campo("prazo", null, LocalDate.of(2026, 12, 20))
			.sinalizar("descricao", "antes", "depois")
			.campo("responsavel", "Ana", "Ana", true);

		assertThat(diferencas.lista()).extracting(Mudanca::getCampo)
			.containsExactly("prioridade", "prazo", "descricao", "responsavel");
		assertThat(diferencas.lista().get(0).getNovo()).isEqualTo("ALTA");
		assertThat(diferencas.lista().get(1).getNovo()).isEqualTo("2026-12-20");
		assertThat(diferencas.lista().get(2).getAnterior()).isNull();
	}

	@Test
	void semMudancaNenhumaFicaVazia() {
		assertThat(new Diferencas().campo("titulo", "A", "A").sinalizar("descricao", null, null).vazia()).isTrue();
	}

	@Test
	void cortaTextosLongos() {
		Mudanca mudanca = new Mudanca("comentario", null, "x".repeat(800));

		assertThat(mudanca.getNovo()).hasSize(Mudanca.TAMANHO_MAXIMO).endsWith("…");
	}

}
