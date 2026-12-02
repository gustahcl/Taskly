import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { HistoricoService } from './historico.service';

describe('HistoricoService', () => {
  let service: HistoricoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(HistoricoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('busca o histórico da tarefa', () => {
    service.daTarefa(7).subscribe();

    http.expectOne('/api/tarefas/7/historico').flush([]);
  });

  it('busca o histórico do projeto paginado', () => {
    service.doProjeto(3, 1, 15).subscribe();

    const req = http.expectOne((r) => r.url === '/api/projetos/3/historico');
    expect(req.request.params.get('page')).toBe('1');
    expect(req.request.params.get('size')).toBe('15');
    req.flush({ conteudo: [], pagina: 1, tamanho: 15, totalElementos: 0, totalPaginas: 0 });
  });
});
