import { DatePipe, PercentPipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { debounceTime } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { mensagemDeErro } from '../../core/auth/mensagem-erro';
import { Dashboard as Dados } from '../../core/dashboard/dashboard.models';
import { DashboardService, salvarArquivo } from '../../core/dashboard/dashboard.service';
import { hojeIso } from '../../core/horas/duracao';
import { DuracaoPipe } from '../../core/horas/duracao.pipe';
import { NOMES_PRIORIDADE, ProjetoResumo } from '../../core/projetos/projetos.models';
import { ProjetosService } from '../../core/projetos/projetos.service';
import { corDoTema, Grafico } from '../../shared/grafico/grafico';
import {
  AtalhoDashboard,
  graficoDeHorasPorDia,
  graficoDeHorasPorProjeto,
  graficoDeStatus,
  periodoDoAtalho,
  taxaDeConclusao,
} from './graficos';

/** Indicadores dos projetos: tarefas por status, atrasadas e horas no período, com filtro de período e projeto. */
@Component({
  selector: 'app-dashboard',
  imports: [
    DatePipe,
    PercentPipe,
    DuracaoPipe,
    RouterLink,
    ReactiveFormsModule,
    Grafico,
    MatButtonModule,
    MatButtonToggleModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatSelectModule,
  ],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard implements OnInit {
  private readonly service = inject(DashboardService);
  private readonly projetosService = inject(ProjetosService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly destroyRef = inject(DestroyRef);

  /** O relatório em CSV é dos projetos que a pessoa gere; só ADMIN e GERENTE podem ser gestores. */
  protected readonly podeExportar = inject(AuthService).temPerfil('ADMIN', 'GERENTE');
  protected readonly nomesPrioridade = NOMES_PRIORIDADE;

  protected readonly atalho = new FormControl<AtalhoDashboard | null>('30d');
  protected readonly filtro = inject(NonNullableFormBuilder).group({
    inicio: [periodoDoAtalho('30d', hojeIso()).inicio],
    fim: [periodoDoAtalho('30d', hojeIso()).fim],
    projetoId: new FormControl<number | null>(null),
  });

  protected readonly projetos = signal<ProjetoResumo[]>([]);
  protected readonly dados = signal<Dados | null>(null);
  protected readonly carregando = signal(true);
  protected readonly exportando = signal(false);
  protected readonly erro = signal<string | null>(null);

  private readonly corPrimaria = corDoTema('--mat-sys-primary', '#005cbb');

  protected readonly taxa = computed(() => {
    const resumo = this.dados()?.resumo;
    return resumo ? taxaDeConclusao(resumo.concluidas, resumo.tarefas) : 0;
  });
  protected readonly graficoStatus = computed(() => graficoDeStatus(this.dados()?.tarefasPorStatus ?? []));
  protected readonly graficoProjetos = computed(() =>
    graficoDeHorasPorProjeto(this.dados()?.horasPorProjeto ?? [], this.corPrimaria),
  );
  protected readonly graficoDias = computed(() => graficoDeHorasPorDia(this.dados()?.horasPorDia ?? [], this.corPrimaria));
  /** Altura das barras por projeto: cresce com a quantidade, para os nomes não se espremerem. */
  protected readonly alturaProjetos = computed(() => Math.max(180, (this.dados()?.horasPorProjeto.length ?? 0) * 40 + 60));

  ngOnInit(): void {
    this.projetosService.listar({ pagina: 0, tamanho: 100, ordenacao: 'nome,asc' }).subscribe({
      next: (pagina) => this.projetos.set(pagina.conteudo),
    });
    this.atalho.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((atalho) => {
      if (atalho) {
        this.filtro.patchValue(periodoDoAtalho(atalho, hojeIso()), { emitEvent: false });
        this.carregar();
      }
    });
    this.filtro.controls.projetoId.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.carregar());
    for (const campo of [this.filtro.controls.inicio, this.filtro.controls.fim]) {
      campo.valueChanges.pipe(debounceTime(400), takeUntilDestroyed(this.destroyRef)).subscribe(() => {
        this.atalho.setValue(null, { emitEvent: false });
        this.carregar();
      });
    }
    this.carregar();
  }

  protected exportarCsv(): void {
    const { inicio, fim, projetoId } = this.filtro.getRawValue();
    this.exportando.set(true);
    this.service.relatorioCsv({ inicio, fim, projetoId }).subscribe({
      next: (arquivo) => {
        salvarArquivo(arquivo);
        this.exportando.set(false);
      },
      error: (erro: unknown) => {
        this.snackBar.open(mensagemDeErro(erro, 'Não foi possível gerar o relatório.'), 'Fechar', { duration: 5000 });
        this.exportando.set(false);
      },
    });
  }

  private carregar(): void {
    const { inicio, fim, projetoId } = this.filtro.getRawValue();
    if (!inicio || !fim) {
      return;
    }
    if (fim < inicio) {
      this.erro.set('O fim do período não pode ser anterior ao início.');
      return;
    }
    this.carregando.set(true);
    this.erro.set(null);
    this.service.carregar({ inicio, fim, projetoId }).subscribe({
      next: (dados) => {
        this.dados.set(dados);
        this.carregando.set(false);
      },
      error: (erro: unknown) => {
        this.erro.set(mensagemDeErro(erro, 'Não foi possível carregar o dashboard.'));
        this.carregando.set(false);
      },
    });
  }
}
