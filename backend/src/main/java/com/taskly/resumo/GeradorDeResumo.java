package com.taskly.resumo;

import com.taskly.resumo.ResumoDtos.DadosDaSemana;

/** Transforma os números da semana num texto corrido para quem acompanha o projeto. */
public interface GeradorDeResumo {

	/**
	 * @return o resumo em Markdown
	 * @throws ResumoIndisponivelException se o texto não puder ser gerado
	 */
	String gerar(DadosDaSemana dados);

}
