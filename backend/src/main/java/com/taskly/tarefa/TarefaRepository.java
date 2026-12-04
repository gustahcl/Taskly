package com.taskly.tarefa;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TarefaRepository extends JpaRepository<Tarefa, Long> {

	List<Tarefa> findByColunaIdOrderByPosicaoAsc(Long colunaId);

	long countByColunaId(Long colunaId);

	/** Todas as tarefas de um quadro, com o responsável, na ordem das colunas. */
	@Query("""
			select t from Tarefa t left join fetch t.responsavel
			where t.coluna.quadro.id = :quadroId
			order by t.posicao""")
	List<Tarefa> doQuadro(Long quadroId);

	/** A tarefa já com coluna, quadro e projeto carregados (para checar o acesso). */
	@Query("""
			select t from Tarefa t
			join fetch t.coluna c join fetch c.quadro q join fetch q.projeto
			left join fetch t.responsavel join fetch t.criadoPor
			where t.id = :id""")
	Optional<Tarefa> buscarCompleta(Long id);

	/** Tarefas de todos os quadros do projeto, na ordem de quadro, coluna e posição. */
	@Query("""
			select t from Tarefa t join fetch t.coluna c join fetch c.quadro q
			where q.projeto.id = :projetoId
			order by q.id, c.posicao, t.posicao""")
	List<Tarefa> doProjeto(Long projetoId);

	/**
	 * Quantidade de tarefas por coluna nos projetos informados. Colunas de quadros diferentes com o mesmo nome
	 * são somadas; a ordem segue a menor posição em que o nome aparece.
	 */
	@Query("""
			select c.nome as status, count(t) as quantidade
			from Tarefa t join t.coluna c join c.quadro q
			where q.projeto.id in :projetos
			group by c.nome
			order by min(c.posicao), c.nome""")
	List<TarefasPorStatus> porStatus(Collection<Long> projetos);

	/** Tarefas concluídas: as que estão na última coluna do seu quadro. */
	@Query("""
			select count(t) from Tarefa t join t.coluna c
			where c.quadro.projeto.id in :projetos
			and c.posicao = (select max(c2.posicao) from Coluna c2 where c2.quadro = c.quadro)""")
	long concluidas(Collection<Long> projetos);

	/** Tarefas do projeto que estão na última coluna do seu quadro, com coluna e responsável. */
	@Query("""
			select t from Tarefa t join fetch t.coluna c left join fetch t.responsavel
			where c.quadro.projeto.id = :projetoId
			and c.posicao = (select max(c2.posicao) from Coluna c2 where c2.quadro = c.quadro)""")
	List<Tarefa> concluidasDoProjeto(Long projetoId);

	/** Tarefas com prazo vencido que ainda não chegaram à última coluna do quadro, das mais antigas para as novas. */
	@Query("""
			select t from Tarefa t
			join fetch t.coluna c join fetch c.quadro q join fetch q.projeto left join fetch t.responsavel
			where q.projeto.id in :projetos and t.prazo < :hoje
			and c.posicao < (select max(c2.posicao) from Coluna c2 where c2.quadro = q)
			order by t.prazo, t.id""")
	List<Tarefa> atrasadas(Collection<Long> projetos, LocalDate hoje);

	interface TarefasPorStatus {

		String getStatus();

		long getQuantidade();

	}

}
