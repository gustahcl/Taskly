package com.taskly.historico;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Um campo alterado, com o valor antes e depois (já convertidos em texto).
 * Datas vão no formato ISO e enums pelo nome; quem exibe decide como formatar.
 */
@Embeddable
public class Mudanca {

	/** Tamanho máximo de cada valor guardado; textos maiores são cortados. */
	static final int TAMANHO_MAXIMO = 500;

	@Column(nullable = false, length = 40)
	private String campo;

	@Column(name = "valor_anterior", length = TAMANHO_MAXIMO)
	private String anterior;

	@Column(name = "valor_novo", length = TAMANHO_MAXIMO)
	private String novo;

	protected Mudanca() {
	}

	public Mudanca(String campo, Object anterior, Object novo) {
		this.campo = campo;
		this.anterior = texto(anterior);
		this.novo = texto(novo);
	}

	public String getCampo() {
		return campo;
	}

	public String getAnterior() {
		return anterior;
	}

	public String getNovo() {
		return novo;
	}

	private static String texto(Object valor) {
		if (valor == null) {
			return null;
		}
		String texto = valor instanceof Enum<?> e ? e.name() : valor.toString();
		return texto.length() > TAMANHO_MAXIMO ? texto.substring(0, TAMANHO_MAXIMO - 1) + "…" : texto;
	}

	/** Monta a lista de mudanças comparando valores antes e depois; campos iguais ficam de fora. */
	public static final class Diferencas {

		private final List<Mudanca> mudancas = new ArrayList<>();

		public Diferencas campo(String campo, Object anterior, Object novo) {
			return campo(campo, anterior, novo, !Objects.equals(anterior, novo));
		}

		/** Para quando a comparação não é pelo valor exibido (ex.: pessoas comparadas pelo id, exibidas pelo nome). */
		public Diferencas campo(String campo, Object anterior, Object novo, boolean mudou) {
			if (mudou) {
				mudancas.add(new Mudanca(campo, anterior, novo));
			}
			return this;
		}

		/** Registra só que o campo mudou, sem guardar os valores (útil para textos longos). */
		public Diferencas sinalizar(String campo, Object anterior, Object novo) {
			if (!Objects.equals(anterior, novo)) {
				mudancas.add(new Mudanca(campo, null, null));
			}
			return this;
		}

		public boolean vazia() {
			return mudancas.isEmpty();
		}

		public List<Mudanca> lista() {
			return List.copyOf(mudancas);
		}

	}

}
