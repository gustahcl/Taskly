import { afterRenderEffect, Component, ElementRef, input, OnDestroy, viewChild } from '@angular/core';
import {
  ArcElement,
  BarController,
  BarElement,
  CategoryScale,
  Chart,
  ChartConfiguration,
  DoughnutController,
  Filler,
  Legend,
  LinearScale,
  LineController,
  LineElement,
  PointElement,
  Tooltip,
} from 'chart.js';

// Só o que os gráficos do Taskly usam, para não carregar o Chart.js inteiro.
Chart.register(
  ArcElement,
  BarController,
  BarElement,
  CategoryScale,
  DoughnutController,
  Filler,
  Legend,
  LinearScale,
  LineController,
  LineElement,
  PointElement,
  Tooltip,
);

/**
 * Canvas do Chart.js controlado por uma configuração. Quando a configuração muda, o gráfico é recriado.
 * O texto alternativo descreve o gráfico para leitores de tela.
 */
@Component({
  selector: 'app-grafico',
  template: `<canvas #canvas role="img" [attr.aria-label]="descricao()"></canvas>`,
  styles: `
    :host {
      display: block;
      position: relative;
      height: var(--altura-grafico, 260px);
    }
  `,
})
export class Grafico implements OnDestroy {
  readonly config = input.required<ChartConfiguration>();
  readonly descricao = input('');

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private grafico?: Chart;

  constructor() {
    afterRenderEffect(() => {
      const config = this.config();
      this.grafico?.destroy();
      this.grafico = new Chart(this.canvas().nativeElement, {
        ...config,
        options: { responsive: true, maintainAspectRatio: false, ...config.options },
      });
    });
  }

  ngOnDestroy(): void {
    this.grafico?.destroy();
  }
}

/**
 * Lê uma cor do tema do Angular Material (variáveis --mat-sys-*) já resolvida em rgb, para o canvas acompanhar o
 * tema. O valor cru da variável pode vir como light-dark(...), que o Chart.js não entende; por isso a cor é
 * aplicada num elemento temporário e lida de volta pelo getComputedStyle.
 */
export function corDoTema(variavel: string, padrao: string): string {
  if (typeof document === 'undefined') {
    return padrao;
  }
  const amostra = document.createElement('span');
  amostra.style.color = `var(${variavel}, ${padrao})`;
  document.body.appendChild(amostra);
  const cor = getComputedStyle(amostra).color;
  amostra.remove();
  return cor || padrao;
}

/** Mesma cor com transparência: aceita #rrggbb e rgb(r, g, b). */
export function comAlfa(cor: string, alfa: number): string {
  const hex = cor.match(/^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})$/i);
  if (hex) {
    const [r, g, b] = hex.slice(1).map((h) => parseInt(h, 16));
    return `rgba(${r}, ${g}, ${b}, ${alfa})`;
  }
  const rgb = cor.match(/^rgba?\((\d+),\s*(\d+),\s*(\d+)/);
  return rgb ? `rgba(${rgb[1]}, ${rgb[2]}, ${rgb[3]}, ${alfa})` : cor;
}
