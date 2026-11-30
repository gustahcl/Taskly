package com.taskly.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class PeriodoTest {

	private static final LocalDate DIA = LocalDate.of(2026, 11, 30);
	private static final Periodo PADRAO = new Periodo(DIA.minusDays(6), DIA);

	@Test
	void semDatasUsaOPadrao() {
		assertThat(Periodo.de(null, null, PADRAO)).isSameAs(PADRAO);
	}

	@Test
	void aceitaUmDiaSoEListaOsDias() {
		Periodo periodo = Periodo.de(DIA, DIA, PADRAO);
		assertThat(periodo.dias()).containsExactly(DIA);
		assertThat(PADRAO.dias()).hasSize(7).startsWith(DIA.minusDays(6)).endsWith(DIA);
	}

	@Test
	void recusaPeriodoIncompletoInvertidoOuLongoDemais() {
		assertThatThrownBy(() -> Periodo.de(DIA, null, PADRAO)).isInstanceOf(RegraDeNegocioException.class);
		assertThatThrownBy(() -> Periodo.de(null, DIA, PADRAO)).isInstanceOf(RegraDeNegocioException.class);
		assertThatThrownBy(() -> Periodo.de(DIA, DIA.minusDays(1), PADRAO))
			.isInstanceOf(RegraDeNegocioException.class);
		assertThat(Periodo.de(DIA.minusDays(Periodo.MAX_DIAS - 1L), DIA, PADRAO).dias()).hasSize(Periodo.MAX_DIAS);
		assertThatThrownBy(() -> Periodo.de(DIA.minusDays(Periodo.MAX_DIAS), DIA, PADRAO))
			.isInstanceOf(RegraDeNegocioException.class);
	}

}
