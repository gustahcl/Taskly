package com.taskly.common;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Intervalo de datas fechado (início e fim inclusos) usado nas consultas de horas e no dashboard. */
public record Periodo(LocalDate inicio, LocalDate fim) {

	/** Maior período aceito nas consultas, para não varrer a base inteira por engano. */
	public static final int MAX_DIAS = 366;

	/**
	 * Valida as datas vindas da requisição. Sem nenhuma das duas, usa o período padrão; com só uma, é erro.
	 */
	public static Periodo de(LocalDate inicio, LocalDate fim, Periodo padrao) {
		if (inicio == null && fim == null) {
			return padrao;
		}
		if (inicio == null || fim == null) {
			throw new RegraDeNegocioException("Informe as duas datas do período (inicio e fim)");
		}
		if (fim.isBefore(inicio)) {
			throw new RegraDeNegocioException("O fim do período não pode ser anterior ao início");
		}
		if (ChronoUnit.DAYS.between(inicio, fim) >= MAX_DIAS) {
			throw new RegraDeNegocioException("O período pode ter no máximo " + MAX_DIAS + " dias");
		}
		return new Periodo(inicio, fim);
	}

	public List<LocalDate> dias() {
		List<LocalDate> dias = new ArrayList<>();
		for (LocalDate dia = inicio; !dia.isAfter(fim); dia = dia.plusDays(1)) {
			dias.add(dia);
		}
		return dias;
	}

}
