package com.taskly.apontamento;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class RelatorioCsvTest {

	@Test
	void horasComVirgulaDecimalEDuasCasas() {
		assertThat(RelatorioCsv.horas(90)).isEqualTo("1,50");
		assertThat(RelatorioCsv.horas(20)).isEqualTo("0,33");
		assertThat(RelatorioCsv.horas(480)).isEqualTo("8,00");
	}

	@Test
	void campoComSeparadorAspasOuQuebraVaiEntreAspas() {
		assertThat(RelatorioCsv.campo("simples")).isEqualTo("simples");
		assertThat(RelatorioCsv.campo("a;b")).isEqualTo("\"a;b\"");
		assertThat(RelatorioCsv.campo("diz \"oi\"")).isEqualTo("\"diz \"\"oi\"\"\"");
		assertThat(RelatorioCsv.campo("linha\nnova")).isEqualTo("\"linha\nnova\"");
	}

	@Test
	void campoQueComecaComoFormulaEhNeutralizado() {
		assertThat(RelatorioCsv.campo("=SOMA(A1)")).isEqualTo("'=SOMA(A1)");
		assertThat(RelatorioCsv.campo("+55 11")).isEqualTo("'+55 11");
		assertThat(RelatorioCsv.campo("@user")).isEqualTo("'@user");
		assertThat(RelatorioCsv.campo("")).isEmpty();
	}

	@Test
	void semApontamentosSaiSoOCabecalhoComBom() {
		assertThat(RelatorioCsv.gerar(List.of()))
			.isEqualTo("\uFEFFData;Projeto;Cliente;Quadro;Tarefa;Pessoa;E-mail;Minutos;Horas;Descrição\r\n");
	}

}
