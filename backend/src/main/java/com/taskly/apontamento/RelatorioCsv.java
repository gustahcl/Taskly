package com.taskly.apontamento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.taskly.projeto.Projeto;
import com.taskly.tarefa.Tarefa;

/**
 * Relatório de horas em CSV no formato que o Excel em português abre direto: separador ";",
 * vírgula decimal e BOM UTF-8 (para os acentos aparecerem certos).
 */
final class RelatorioCsv {

	private static final String BOM = "\uFEFF";
	private static final String SEP = ";";
	private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final List<String> CABECALHO = List.of("Data", "Projeto", "Cliente", "Quadro", "Tarefa", "Pessoa",
			"E-mail", "Minutos", "Horas", "Descrição");

	private RelatorioCsv() {
	}

	static String gerar(List<Apontamento> apontamentos) {
		StringBuilder csv = new StringBuilder(BOM);
		linha(csv, CABECALHO);
		for (Apontamento a : apontamentos) {
			Tarefa tarefa = a.getTarefa();
			Projeto projeto = tarefa.getColuna().getQuadro().getProjeto();
			linha(csv, List.of(DATA_BR.format(a.getData()), projeto.getNome(), texto(projeto.getCliente()),
					tarefa.getColuna().getQuadro().getNome(), tarefa.getTitulo(), a.getUsuario().getNome(),
					a.getUsuario().getEmail(), String.valueOf(a.getMinutos()), horas(a.getMinutos()),
					texto(a.getDescricao())));
		}
		return csv.toString();
	}

	/** 90 → "1,50". */
	static String horas(int minutos) {
		return BigDecimal.valueOf(minutos).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP).toPlainString()
			.replace('.', ',');
	}

	private static void linha(StringBuilder csv, List<String> campos) {
		csv.append(String.join(SEP, campos.stream().map(RelatorioCsv::campo).toList())).append("\r\n");
	}

	/**
	 * Aspas quando o campo tem separador, aspas ou quebra de linha. Campos que começam com =, +, - ou @ ganham
	 * um apóstrofo na frente para a planilha não interpretá-los como fórmula.
	 */
	static String campo(String valor) {
		String v = valor;
		if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
			v = "'" + v;
		}
		if (v.contains(SEP) || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
			v = "\"" + v.replace("\"", "\"\"") + "\"";
		}
		return v;
	}

	private static String texto(String valor) {
		return valor == null ? "" : valor;
	}

}
