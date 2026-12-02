package com.taskly.historico;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AlteracaoRepository extends JpaRepository<Alteracao, Long> {

	/** Histórico de uma tarefa, do mais recente para o mais antigo. */
	@EntityGraph(attributePaths = "usuario")
	@Query("select a from Alteracao a where a.tarefaId = :tarefaId order by a.criadoEm desc, a.id desc")
	List<Alteracao> daTarefa(Long tarefaId);

	/** Histórico do projeto inteiro, do mais recente para o mais antigo. */
	@EntityGraph(attributePaths = "usuario")
	@Query(value = "select a from Alteracao a where a.projeto.id = :projetoId order by a.criadoEm desc, a.id desc",
			countQuery = "select count(a) from Alteracao a where a.projeto.id = :projetoId")
	Page<Alteracao> doProjeto(Long projetoId, Pageable pageable);

}
