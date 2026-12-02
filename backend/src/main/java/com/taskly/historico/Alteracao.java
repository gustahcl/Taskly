package com.taskly.historico;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;

import com.taskly.projeto.Projeto;
import com.taskly.usuario.Usuario;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

/** Um registro do histórico: quem fez o quê, em qual projeto (e tarefa) e quando. Nunca é alterado. */
@Entity
@Table(name = "historico")
public class Alteracao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "projeto_id", nullable = false, updatable = false)
	private Projeto projeto;

	@Column(name = "tarefa_id", updatable = false)
	private Long tarefaId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "usuario_id", updatable = false)
	private Usuario usuario;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 40, updatable = false)
	private Acao acao;

	@Column(length = 200, updatable = false)
	private String referencia;

	@ElementCollection
	@CollectionTable(name = "historico_mudancas", joinColumns = @JoinColumn(name = "historico_id"))
	@OrderColumn(name = "ordem")
	@BatchSize(size = 50)
	private List<Mudanca> mudancas = new ArrayList<>();

	@CreationTimestamp
	@Column(name = "criado_em", nullable = false, updatable = false)
	private Instant criadoEm;

	protected Alteracao() {
	}

	Alteracao(Projeto projeto, Long tarefaId, Usuario usuario, Acao acao, String referencia,
			List<Mudanca> mudancas) {
		this.projeto = projeto;
		this.tarefaId = tarefaId;
		this.usuario = usuario;
		this.acao = acao;
		this.referencia = referencia;
		this.mudancas.addAll(mudancas);
	}

	public Long getId() {
		return id;
	}

	public Projeto getProjeto() {
		return projeto;
	}

	public Long getTarefaId() {
		return tarefaId;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public Acao getAcao() {
		return acao;
	}

	public String getReferencia() {
		return referencia;
	}

	public List<Mudanca> getMudancas() {
		return mudancas;
	}

	public Instant getCriadoEm() {
		return criadoEm;
	}

}
