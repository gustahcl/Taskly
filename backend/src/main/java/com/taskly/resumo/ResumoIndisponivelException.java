package com.taskly.resumo;

/** O resumo não pôde ser gerado: o serviço de IA não está configurado ou falhou (HTTP 503). */
public class ResumoIndisponivelException extends RuntimeException {

	public ResumoIndisponivelException(String mensagem) {
		super(mensagem);
	}

	public ResumoIndisponivelException(String mensagem, Throwable causa) {
		super(mensagem, causa);
	}

}
