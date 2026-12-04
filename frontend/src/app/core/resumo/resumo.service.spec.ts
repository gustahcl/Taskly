import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ResumoService } from './resumo.service';

describe('ResumoService', () => {
  let service: ResumoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ResumoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('busca os dados da semana', () => {
    service.dados(3).subscribe();

    expect(http.expectOne('/api/projetos/3/resumo-semanal/dados').request.method).toBe('GET');
  });

  it('pede a geração do resumo', () => {
    service.gerar(3).subscribe();

    expect(http.expectOne('/api/projetos/3/resumo-semanal').request.method).toBe('POST');
  });
});
