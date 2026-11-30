import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { salvarSessao, USUARIO_MEMBRO } from '../../core/auth/testing';
import { Dashboard as Dados } from '../../core/dashboard/dashboard.models';
import { Grafico } from '../../shared/grafico/grafico';
import { Dashboard } from './dashboard';

/** O jsdom não tem canvas: troca o gráfico real por um marcador. */
@Component({ selector: 'app-grafico', template: '<div class="grafico-falso">{{ descricao() }}</div>' })
class GraficoFalso {
  readonly config = input<unknown>();
  readonly descricao = input('');
}

const DADOS: Dados = {
  inicio: '2026-11-01',
  fim: '2026-11-30',
  projetoId: null,
  resumo: { projetos: 2, tarefas: 8, concluidas: 2, atrasadas: 1, minutosNoPeriodo: 150 },
  tarefasPorStatus: [
    { status: 'A fazer', quantidade: 6 },
    { status: 'Concluído', quantidade: 2 },
  ],
  horasPorProjeto: [{ projetoId: 1, nome: 'Portal', cliente: 'ACME', minutos: 150 }],
  horasPorDia: [{ data: '2026-11-30', minutos: 150 }],
  atrasadas: [
    {
      id: 9,
      titulo: 'Login com SSO',
      prazo: '2026-11-25',
      diasDeAtraso: 5,
      prioridade: 'ALTA',
      coluna: 'A fazer',
      quadroId: 3,
      projetoId: 1,
      projetoNome: 'Portal',
      responsavel: null,
    },
  ],
};

describe('Dashboard', () => {
  let fixture: ComponentFixture<Dashboard>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  async function criar(perfil: 'MEMBRO' | 'GERENTE'): Promise<void> {
    localStorage.clear();
    salvarSessao({ ...USUARIO_MEMBRO, perfil });
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    })
      .overrideComponent(Dashboard, { remove: { imports: [Grafico] }, add: { imports: [GraficoFalso] } })
      .compileComponents();
    fixture = TestBed.createComponent(Dashboard);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne((r) => r.url === '/api/projetos').flush({ conteudo: [], totalElementos: 0 });
  }

  afterEach(() => http.verify());

  it('mostra os indicadores, os gráficos e as tarefas atrasadas', async () => {
    await criar('MEMBRO');
    const req = http.expectOne((r) => r.url === '/api/dashboard');
    expect(req.request.params.get('inicio')).toBeTruthy();
    req.flush(DADOS);
    fixture.detectChanges();

    const numeros = Array.from(elemento.querySelectorAll('.numero .valor')).map((e) => e.textContent?.trim());
    expect(numeros).toEqual(['8', '25%', '1', '2h30']);
    expect(elemento.querySelectorAll('.grafico-falso')).toHaveLength(3);
    expect(elemento.querySelector('.atrasadas')?.textContent).toContain('Login com SSO');
    expect(elemento.querySelector('.atrasadas')?.textContent).toContain('Sem responsável');
    // Membro não gere projetos, então não vê a exportação.
    expect(elemento.textContent).not.toContain('Exportar horas');
  });

  it('avisa quando a pessoa não participa de nenhum projeto', async () => {
    await criar('GERENTE');
    http.expectOne((r) => r.url === '/api/dashboard').flush({
      ...DADOS,
      resumo: { projetos: 0, tarefas: 0, concluidas: 0, atrasadas: 0, minutosNoPeriodo: 0 },
      tarefasPorStatus: [],
      horasPorProjeto: [],
      atrasadas: [],
    });
    fixture.detectChanges();

    expect(elemento.textContent).toContain('não participa de nenhum projeto');
    expect(elemento.querySelectorAll('.grafico-falso')).toHaveLength(0);
    expect(elemento.textContent).toContain('Exportar horas');
  });
});
