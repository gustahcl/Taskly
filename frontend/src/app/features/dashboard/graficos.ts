import { ChartConfiguration } from 'chart.js';

import { HorasNoDia, HorasPorProjeto, TarefasPorStatus } from '../../core/dashboard/dashboard.models';
import { fimDoMes, formatarDuracao, inicioDoMes, somarDias } from '../../core/horas/duracao';
import { comAlfa } from '../../shared/grafico/grafico';

/** Paleta categórica dos gráficos (status e projetos). */
export const PALETA = ['#2563eb', '#f59e0b', '#16a34a', '#9333ea', '#dc2626', '#0891b2', '#65a30d', '#db2777'];

export type AtalhoDashboard = '7d' | '30d' | 'mes' | 'mes-passado';

/** Período de cada atalho, a partir de hoje (yyyy-MM-dd). */
export function periodoDoAtalho(atalho: AtalhoDashboard, hoje: string): { inicio: string; fim: string } {
  switch (atalho) {
    case '7d':
      return { inicio: somarDias(hoje, -6), fim: hoje };
    case '30d':
      return { inicio: somarDias(hoje, -29), fim: hoje };
    case 'mes':
      return { inicio: inicioDoMes(hoje), fim: fimDoMes(hoje) };
    case 'mes-passado': {
      const ultimoDoMesPassado = somarDias(inicioDoMes(hoje), -1);
      return { inicio: inicioDoMes(ultimoDoMesPassado), fim: ultimoDoMesPassado };
    }
  }
}

/** "2026-11-30" → "30/11". */
export function diaMes(iso: string): string {
  return `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;
}

/** Rosca com a quantidade de tarefas em cada status (coluna do kanban). */
export function graficoDeStatus(status: TarefasPorStatus[]): ChartConfiguration<'doughnut'> {
  return {
    type: 'doughnut',
    data: {
      labels: status.map((s) => s.status),
      datasets: [
        {
          data: status.map((s) => s.quantidade),
          backgroundColor: status.map((_, i) => PALETA[i % PALETA.length]),
          borderWidth: 0,
        },
      ],
    },
    options: {
      cutout: '62%',
      plugins: { legend: { position: 'bottom', labels: { usePointStyle: true, boxWidth: 8 } } },
    },
  };
}

/** Barras horizontais com as horas de cada projeto no período. */
export function graficoDeHorasPorProjeto(projetos: HorasPorProjeto[], cor: string): ChartConfiguration<'bar'> {
  return {
    type: 'bar',
    data: {
      labels: projetos.map((p) => p.nome),
      datasets: [
        {
          label: 'Horas',
          data: projetos.map((p) => horas(p.minutos)),
          backgroundColor: cor,
          borderRadius: 4,
          maxBarThickness: 28,
        },
      ],
    },
    options: {
      indexAxis: 'y',
      plugins: {
        legend: { display: false },
        tooltip: { callbacks: { label: (item) => formatarDuracao(projetos[item.dataIndex].minutos) } },
      },
      scales: { x: { beginAtZero: true, ticks: { callback: (v) => `${v}h` } }, y: { grid: { display: false } } },
    },
  };
}

/** Linha com o total de horas apontadas em cada dia do período. */
export function graficoDeHorasPorDia(dias: HorasNoDia[], cor: string): ChartConfiguration<'line'> {
  return {
    type: 'line',
    data: {
      labels: dias.map((d) => diaMes(d.data)),
      datasets: [
        {
          label: 'Horas',
          data: dias.map((d) => horas(d.minutos)),
          borderColor: cor,
          backgroundColor: comAlfa(cor, 0.15),
          fill: true,
          cubicInterpolationMode: 'monotone',
          pointRadius: dias.length > 45 ? 0 : 3,
        },
      ],
    },
    options: {
      plugins: {
        legend: { display: false },
        tooltip: { callbacks: { label: (item) => formatarDuracao(dias[item.dataIndex].minutos) } },
      },
      scales: {
        y: { beginAtZero: true, ticks: { callback: (v) => `${v}h` } },
        x: { grid: { display: false }, ticks: { maxTicksLimit: 10 } },
      },
    },
  };
}

/** Minutos → horas com até duas casas (90 → 1.5). */
export function horas(minutos: number): number {
  return Math.round((minutos / 60) * 100) / 100;
}

/** Fração de tarefas concluídas, de 0 a 1 (0 quando não há tarefas). */
export function taxaDeConclusao(concluidas: number, total: number): number {
  return total ? concluidas / total : 0;
}
