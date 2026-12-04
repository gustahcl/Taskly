import { Clipboard } from '@angular/cdk/clipboard';
import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';

import { mensagemDeErro } from '../../../core/auth/mensagem-erro';
import { formatarDuracao } from '../../../core/horas/duracao';
import { interpretarMarkdown } from '../../../core/resumo/markdown';
import { ResumoSemanal } from '../../../core/resumo/resumo.models';
import { ResumoService } from '../../../core/resumo/resumo.service';

export interface DadosResumoDialog {
  projetoId: number;
  projetoNome: string;
}

/** Gera o resumo dos últimos 7 dias do projeto com IA e mostra o texto, que pode ser copiado. */
@Component({
  selector: 'app-resumo-dialog',
  imports: [DatePipe, MatButtonModule, MatDialogModule, MatIconModule, MatProgressBarModule],
  templateUrl: './resumo-dialog.html',
  styleUrl: './resumo-dialog.scss',
})
export class ResumoDialog implements OnInit {
  protected readonly dados = inject<DadosResumoDialog>(MAT_DIALOG_DATA);
  private readonly service = inject(ResumoService);
  private readonly clipboard = inject(Clipboard);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly resumo = signal<ResumoSemanal | null>(null);
  protected readonly gerando = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly blocos = computed(() => interpretarMarkdown(this.resumo()?.texto ?? ''));
  protected readonly duracao = formatarDuracao;

  ngOnInit(): void {
    this.gerar();
  }

  protected gerar(): void {
    this.gerando.set(true);
    this.erro.set(null);
    this.service.gerar(this.dados.projetoId).subscribe({
      next: (resumo) => {
        this.resumo.set(resumo);
        this.gerando.set(false);
      },
      error: (erro: unknown) => {
        this.erro.set(mensagemDeErro(erro, 'Não foi possível gerar o resumo.'));
        this.gerando.set(false);
      },
    });
  }

  protected copiar(): void {
    const texto = this.resumo()?.texto;
    if (texto && this.clipboard.copy(texto)) {
      this.snackBar.open('Resumo copiado.', 'OK', { duration: 2500 });
    }
  }
}
