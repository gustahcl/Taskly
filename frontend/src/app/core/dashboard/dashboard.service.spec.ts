import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { Arquivo, DashboardService, nomeDoArquivo } from './dashboard.service';

describe('DashboardService', () => {
  let service: DashboardService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(DashboardService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('carrega o dashboard com o período e, se houver, o projeto', () => {
    service.carregar({ inicio: '2026-11-01', fim: '2026-11-30' }).subscribe();
    service.carregar({ inicio: '2026-11-01', fim: '2026-11-30', projetoId: 4 }).subscribe();

    const [semProjeto, comProjeto] = http.match((r) => r.url === '/api/dashboard');
    expect(semProjeto.request.params.get('inicio')).toBe('2026-11-01');
    expect(semProjeto.request.params.has('projetoId')).toBe(false);
    expect(comProjeto.request.params.get('projetoId')).toBe('4');
    semProjeto.flush({});
    comProjeto.flush({});
  });

  it('baixa o CSV usando o nome de arquivo enviado pela API', () => {
    let arquivo: Arquivo | undefined;
    service.relatorioCsv({ inicio: '2026-11-01', fim: '2026-11-30' }).subscribe((a) => (arquivo = a));

    const req = http.expectOne((r) => r.url === '/api/apontamentos/relatorio.csv');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['Data;Projeto']), {
      headers: { 'Content-Disposition': 'attachment; filename="horas_2026-11-01_a_2026-11-30.csv"' },
    });

    expect(arquivo?.nome).toBe('horas_2026-11-01_a_2026-11-30.csv');
  });

  it('lê o nome do arquivo do Content-Disposition', () => {
    expect(nomeDoArquivo('attachment; filename="a.csv"')).toBe('a.csv');
    expect(nomeDoArquivo('attachment; filename=b.csv')).toBe('b.csv');
    expect(nomeDoArquivo(null)).toBeNull();
  });
});
