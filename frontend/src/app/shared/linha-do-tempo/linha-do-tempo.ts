import { DatePipe } from '@angular/common';
import { booleanAttribute, Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { descreverAlteracao } from '../../core/historico/historico';
import { Alteracao } from '../../core/historico/historico.models';

/** Lista vertical de alterações: ícone da ação, quem fez, o quê e quando. */
@Component({
  selector: 'app-linha-do-tempo',
  imports: [DatePipe, MatIconModule],
  template: `
    <ol class="linha">
      @for (item of itens(); track item.alteracao.id) {
        <li>
          <span class="marcador" aria-hidden="true"
            ><mat-icon>{{ item.descricao.icone }}</mat-icon></span
          >
          <div class="corpo">
            <p class="frase">
              <strong>{{ item.alteracao.usuario?.nome ?? 'Alguém' }}</strong>
              {{ item.descricao.frase }}
            </p>
            @for (detalhe of item.descricao.detalhes; track $index) {
              <p class="detalhe">{{ detalhe }}</p>
            }
            <time [attr.datetime]="item.alteracao.criadoEm">
              {{ item.alteracao.criadoEm | date: 'dd/MM/yyyy HH:mm' }}
            </time>
          </div>
        </li>
      }
    </ol>
    @if (itens().length === 0) {
      <p class="vazio">Nenhuma alteração registrada.</p>
    }
  `,
  styles: `
    .linha {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    li {
      position: relative;
      display: flex;
      gap: 12px;
      padding-bottom: 16px;
    }

    /* Traço ligando os marcadores. */
    li:not(:last-child)::before {
      content: '';
      position: absolute;
      top: 32px;
      bottom: 0;
      left: 15px;
      width: 2px;
      background: var(--mat-sys-outline-variant);
    }

    .marcador {
      display: grid;
      flex: none;
      place-items: center;
      width: 32px;
      height: 32px;
      border-radius: 50%;
      background: var(--mat-sys-secondary-container);
      color: var(--mat-sys-on-secondary-container);

      mat-icon {
        width: 18px;
        height: 18px;
        font-size: 18px;
      }
    }

    .corpo {
      flex: 1;
      min-width: 0;
      padding-top: 5px;
    }

    p {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .detalhe {
      margin-top: 2px;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-small);
      white-space: pre-line;
    }

    time {
      display: block;
      margin-top: 2px;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-label-small);
    }

    .vazio {
      color: var(--mat-sys-on-surface-variant);
    }
  `,
})
export class LinhaDoTempo {
  readonly alteracoes = input.required<Alteracao[]>();
  /** Exibida dentro da própria tarefa: omite o título dela nas frases. */
  readonly naTarefa = input(false, { transform: booleanAttribute });

  protected readonly itens = computed(() =>
    this.alteracoes().map((alteracao) => ({
      alteracao,
      descricao: descreverAlteracao(alteracao, this.naTarefa()),
    })),
  );
}
