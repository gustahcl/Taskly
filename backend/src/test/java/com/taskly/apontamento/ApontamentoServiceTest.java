package com.taskly.apontamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.taskly.TestData;
import com.taskly.apontamento.ApontamentoDtos.ApontamentoRequest;
import com.taskly.apontamento.ApontamentoDtos.Consolidado;
import com.taskly.apontamento.ApontamentoDtos.MinhasHoras;
import com.taskly.apontamento.ApontamentoRepository.HorasPorProjetoEPessoa;
import com.taskly.common.AcessoNegadoException;
import com.taskly.common.RecursoNaoEncontradoException;
import com.taskly.common.RegraDeNegocioException;
import com.taskly.projeto.PapelProjeto;
import com.taskly.projeto.Projeto;
import com.taskly.projeto.ProjetoRepository;
import com.taskly.projeto.ProjetoService;
import com.taskly.quadro.Quadro;
import com.taskly.tarefa.Tarefa;
import com.taskly.tarefa.TarefaService;
import com.taskly.usuario.Perfil;
import com.taskly.usuario.Usuario;
import com.taskly.usuario.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ApontamentoServiceTest {

	/** 30/11/2026 ao meio-dia em São Paulo. */
	private static final Instant AGORA = Instant.parse("2026-11-30T15:00:00Z");
	private static final LocalDate HOJE = LocalDate.of(2026, 11, 30);

	@Mock
	private ApontamentoRepository apontamentoRepository;

	@Mock
	private TarefaService tarefaService;

	@Mock
	private ProjetoService projetoService;

	@Mock
	private ProjetoRepository projetoRepository;

	@Mock
	private UsuarioRepository usuarioRepository;

	private ApontamentoService service;

	private final Usuario gestor = TestData.usuario(1L, "Gil", Perfil.GERENTE);
	private final Usuario colaborador = TestData.usuario(2L, "Cora", Perfil.MEMBRO);
	private final Usuario admin = TestData.usuario(3L, "Alice", Perfil.ADMIN);
	private Tarefa tarefa;

	@BeforeEach
	void setUp() {
		service = new ApontamentoService(apontamentoRepository, tarefaService, projetoService, projetoRepository,
				usuarioRepository, new HorasProperties(Duration.ofHours(8), ZoneId.of("America/Sao_Paulo")),
				Clock.fixed(AGORA, ZoneOffset.UTC));
		Projeto projeto = TestData.projeto(10L, gestor);
		projeto.adicionarMembro(colaborador, PapelProjeto.COLABORADOR);
		Quadro quadro = new Quadro(projeto, "Sprint 1");
		tarefa = new Tarefa(quadro.getColunas().get(0), 0, gestor);
		ReflectionTestUtils.setField(tarefa, "id", 50L);
	}

	private Apontamento apontamentoDe(Usuario autor, long id) {
		Apontamento apontamento = new Apontamento(tarefa, autor);
		apontamento.atualizar(HOJE, 60, null);
		ReflectionTestUtils.setField(apontamento, "id", id);
		return apontamento;
	}

	@Test
	void registraHorasDoMembroComDescricaoAparada() {
		when(tarefaService.buscarVisivel(50L, TestData.logado(colaborador))).thenReturn(tarefa);
		when(usuarioRepository.travar(2L)).thenReturn(Optional.of(colaborador));
		when(apontamentoRepository.minutosNoDia(2L, HOJE, 0L)).thenReturn(120L);
		when(apontamentoRepository.save(any(Apontamento.class))).thenAnswer(inv -> inv.getArgument(0));

		var resposta = service.registrar(50L, TestData.logado(colaborador), new ApontamentoRequest(HOJE, 90, "  Login "));

		assertThat(resposta.minutos()).isEqualTo(90);
		assertThat(resposta.descricao()).isEqualTo("Login");
		assertThat(resposta.podeEditar()).isTrue();
	}

	@Test
	void naoAceitaDataFutura() {
		when(tarefaService.buscarVisivel(50L, TestData.logado(colaborador))).thenReturn(tarefa);
		when(usuarioRepository.travar(2L)).thenReturn(Optional.of(colaborador));

		assertThatThrownBy(() -> service.registrar(50L, TestData.logado(colaborador),
				new ApontamentoRequest(HOJE.plusDays(1), 60, null)))
			.isInstanceOf(RegraDeNegocioException.class)
			.hasMessageContaining("futuras");
		verify(apontamentoRepository, never()).save(any());
	}

	@Test
	void naoPassaDoLimiteDiarioSomandoOsOutrosApontamentos() {
		when(tarefaService.buscarVisivel(50L, TestData.logado(colaborador))).thenReturn(tarefa);
		when(usuarioRepository.travar(2L)).thenReturn(Optional.of(colaborador));
		when(apontamentoRepository.minutosNoDia(2L, HOJE, 0L)).thenReturn(7 * 60L + 30);

		assertThatThrownBy(() -> service.registrar(50L, TestData.logado(colaborador),
				new ApontamentoRequest(HOJE, 31, null)))
			.isInstanceOf(RegraDeNegocioException.class)
			.hasMessage("O limite é de 8h por dia; você já tem 7h30 apontadas em 30/11/2026");
	}

	@Test
	void adminQueNaoEhMembroNaoApontaHoras() {
		when(tarefaService.buscarVisivel(50L, TestData.logado(admin))).thenReturn(tarefa);

		assertThatThrownBy(() -> service.registrar(50L, TestData.logado(admin), new ApontamentoRequest(HOJE, 60, null)))
			.isInstanceOf(AcessoNegadoException.class);
	}

	@Test
	void soOAutorEditaOApontamento() {
		Apontamento doColaborador = apontamentoDe(colaborador, 7L);
		when(apontamentoRepository.buscarCompleto(7L)).thenReturn(Optional.of(doColaborador));
		when(projetoService.podeVer(any(), eq(TestData.logado(gestor)))).thenReturn(true);

		assertThatThrownBy(() -> service.atualizar(7L, TestData.logado(gestor), new ApontamentoRequest(HOJE, 30, null)))
			.isInstanceOf(AcessoNegadoException.class);
	}

	@Test
	void quemNaoVeOProjetoRecebe404AoExcluir() {
		Apontamento doColaborador = apontamentoDe(colaborador, 7L);
		Usuario estranho = TestData.usuario(9L, "Eva", Perfil.MEMBRO);
		when(apontamentoRepository.buscarCompleto(7L)).thenReturn(Optional.of(doColaborador));
		when(projetoService.podeVer(any(), eq(TestData.logado(estranho)))).thenReturn(false);

		assertThatThrownBy(() -> service.excluir(7L, TestData.logado(estranho)))
			.isInstanceOf(RecursoNaoEncontradoException.class);
		verify(apontamentoRepository, never()).delete(any());
	}

	@Test
	void minhasHorasSemDatasUsaASemanaAtualComTodosOsDias() {
		Apontamento a = apontamentoDe(colaborador, 7L);
		when(apontamentoRepository.doUsuarioNoPeriodo(2L, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6)))
			.thenReturn(List.of(a));

		MinhasHoras horas = service.minhas(TestData.logado(colaborador), null, null);

		assertThat(horas.inicio()).isEqualTo(LocalDate.of(2026, 11, 30));
		assertThat(horas.dias()).hasSize(7);
		assertThat(horas.dias().get(0).minutos()).isEqualTo(60);
		assertThat(horas.totalMinutos()).isEqualTo(60);
		assertThat(horas.limiteDiarioMinutos()).isEqualTo(480);
	}

	@Test
	void periodoIncompletoOuInvertidoEhRecusado() {
		assertThatThrownBy(() -> service.minhas(TestData.logado(colaborador), HOJE, null))
			.isInstanceOf(RegraDeNegocioException.class);
		assertThatThrownBy(() -> service.minhas(TestData.logado(colaborador), HOJE, HOJE.minusDays(1)))
			.isInstanceOf(RegraDeNegocioException.class);
		assertThatThrownBy(() -> service.minhas(TestData.logado(colaborador), HOJE.minusDays(400), HOJE))
			.isInstanceOf(RegraDeNegocioException.class)
			.hasMessageContaining("366");
	}

	@Test
	void consolidadoDeQuemNaoGereNadaVemVazioSemConsultarAsHoras() {
		when(projetoRepository.geridosPor(2L)).thenReturn(List.of());

		Consolidado consolidado = service.consolidado(TestData.logado(colaborador), HOJE, HOJE, null);

		assertThat(consolidado.totalMinutos()).isZero();
		verify(apontamentoRepository, never()).consolidado(any(), any(), anyCollection());
	}

	@Test
	void consolidadoSomaPorPessoaEPorProjetoDoMaiorParaOMenor() {
		when(projetoRepository.geridosPor(1L)).thenReturn(List.of(10L, 11L));
		when(apontamentoRepository.consolidado(HOJE, HOJE, List.of(10L, 11L))).thenReturn(List.of(
				linha(10L, "Portal", 1L, "Gil", 60), linha(10L, "Portal", 2L, "Cora", 120),
				linha(11L, "App", 2L, "Cora", 300)));

		Consolidado consolidado = service.consolidado(TestData.logado(gestor), HOJE, HOJE, null);

		assertThat(consolidado.totalMinutos()).isEqualTo(480);
		assertThat(consolidado.porPessoa()).extracting("nome", "minutos")
			.containsExactly(tuple("Cora", 420L), tuple("Gil", 60L));
		assertThat(consolidado.porProjeto()).extracting("nome").containsExactly("App", "Portal");
		assertThat(consolidado.linhas()).hasSize(3);
	}

	@Test
	void relatorioDeUmProjetoExigeSerGestorDele() {
		when(projetoService.buscarGerenciavel(10L, TestData.logado(colaborador)))
			.thenThrow(new AcessoNegadoException("Só o gestor do projeto pode fazer isso"));

		assertThatThrownBy(() -> service.relatorio(TestData.logado(colaborador), HOJE, HOJE, 10L))
			.isInstanceOf(AcessoNegadoException.class);
		verify(apontamentoRepository, never()).relatorio(any(), any(), anyCollection());
	}

	@Test
	void relatorioDoAdminSemFiltroPegaTodosOsProjetos() {
		when(projetoRepository.todosOsIds()).thenReturn(List.of(10L, 11L));
		when(apontamentoRepository.relatorio(HOJE, HOJE, List.of(10L, 11L))).thenReturn(List.of());

		service.relatorio(TestData.logado(admin), HOJE, HOJE, null);

		verify(projetoRepository, never()).geridosPor(anyLong());
	}

	private static HorasPorProjetoEPessoa linha(Long projetoId, String projeto, Long usuarioId, String usuario,
			long minutos) {
		return new HorasPorProjetoEPessoa() {

			public Long getProjetoId() {
				return projetoId;
			}

			public String getProjetoNome() {
				return projeto;
			}

			public String getCliente() {
				return null;
			}

			public Long getUsuarioId() {
				return usuarioId;
			}

			public String getUsuarioNome() {
				return usuario;
			}

			public long getMinutos() {
				return minutos;
			}

		};
	}

}
