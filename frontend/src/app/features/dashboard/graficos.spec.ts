import {
  diaMes,
  graficoDeHorasPorDia,
  graficoDeHorasPorProjeto,
  graficoDeStatus,
  horas,
  periodoDoAtalho,
  taxaDeConclusao,
} from './graficos';

describe('gráficos do dashboard', () => {
  it('calcula o período de cada atalho', () => {
    expect(periodoDoAtalho('7d', '2026-11-30')).toEqual({ inicio: '2026-11-24', fim: '2026-11-30' });
    expect(periodoDoAtalho('30d', '2026-11-30')).toEqual({ inicio: '2026-11-01', fim: '2026-11-30' });
    expect(periodoDoAtalho('mes', '2026-11-30')).toEqual({ inicio: '2026-11-01', fim: '2026-11-30' });
    expect(periodoDoAtalho('mes-passado', '2026-03-10')).toEqual({ inicio: '2026-02-01', fim: '2026-02-28' });
  });

  it('converte minutos em horas e formata o dia', () => {
    expect(horas(90)).toBe(1.5);
    expect(horas(20)).toBe(0.33);
    expect(diaMes('2026-11-05')).toBe('05/11');
  });

  it('calcula a taxa de conclusão sem dividir por zero', () => {
    expect(taxaDeConclusao(2, 8)).toBe(0.25);
    expect(taxaDeConclusao(0, 0)).toBe(0);
  });

  it('monta a rosca de status com uma cor por fatia', () => {
    const config = graficoDeStatus([
      { status: 'A fazer', quantidade: 3 },
      { status: 'Concluído', quantidade: 5 },
    ]);
    expect(config.data.labels).toEqual(['A fazer', 'Concluído']);
    expect(config.data.datasets[0].data).toEqual([3, 5]);
    expect(new Set(config.data.datasets[0].backgroundColor as string[]).size).toBe(2);
  });

  it('monta as barras por projeto e a linha por dia em horas', () => {
    const projetos = graficoDeHorasPorProjeto([{ projetoId: 1, nome: 'Portal', cliente: null, minutos: 150 }], '#000');
    expect(projetos.data.labels).toEqual(['Portal']);
    expect(projetos.data.datasets[0].data).toEqual([2.5]);
    expect(projetos.options?.indexAxis).toBe('y');

    const dias = graficoDeHorasPorDia(
      [
        { data: '2026-11-29', minutos: 0 },
        { data: '2026-11-30', minutos: 480 },
      ],
      '#000',
    );
    expect(dias.data.labels).toEqual(['29/11', '30/11']);
    expect(dias.data.datasets[0].data).toEqual([0, 8]);
  });
});
