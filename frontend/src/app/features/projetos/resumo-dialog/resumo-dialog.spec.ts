import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA } from '@angular/material/dialog';

import { ResumoSemanal } from '../../../core/resumo/resumo.models';
import { ResumoDialog } from './resumo-dialog';

const RESUMO: ResumoSemanal = {
  texto: 'Semana com <b>uma</b> entrega.\n\n### Pontos de atenção\n- **Login** está atrasada',
  geradoEm: '2026-12-04T13:00:00Z',
  dados: {
    projetoId: 3,
    projeto: 'Portal',
    cliente: null,
    inicio: '2026-11-28',
    fim: '2026-12-04',
    tarefasPorStatus: [],
    tarefasCriadas: 2,
    concluidas: [{ id: 1, titulo: 'Deploy', responsavel: 'Cora', concluidaEm: '2026-12-04' }],
    atrasadas: [],
    minutos: 150,
    horasPorPessoa: [],
  },
};

describe('ResumoDialog', () => {
  let fixture: ComponentFixture<ResumoDialog>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResumoDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: { projetoId: 3, projetoNome: 'Portal' } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(ResumoDialog);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('gera ao abrir e mostra números e texto, sem interpretar HTML', () => {
    expect(elemento.textContent).toContain('Analisando');

    http.expectOne('/api/projetos/3/resumo-semanal').flush(RESUMO);
    fixture.detectChanges();

    expect(elemento.querySelector('.numeros')?.textContent).toContain('1 concluída');
    expect(elemento.querySelector('.numeros')?.textContent).toContain('2h30');
    expect(elemento.querySelector('.texto h3')?.textContent).toContain('Pontos de atenção');
    expect(elemento.querySelector('.texto li strong')?.textContent).toBe('Login');
    expect(elemento.querySelector('.texto p')?.textContent).toContain('<b>uma</b>');
    expect(elemento.querySelector('.texto b')).toBeNull();
  });

  it('mostra o erro da API e permite tentar de novo', () => {
    http
      .expectOne('/api/projetos/3/resumo-semanal')
      .flush(
        { status: 503, detail: 'O resumo com IA não está configurado neste servidor' },
        { status: 503, statusText: 'Service Unavailable' },
      );
    fixture.detectChanges();
    expect(elemento.querySelector('[role="alert"]')?.textContent).toContain('não está configurado');

    const botao = Array.from(elemento.ownerDocument.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Gerar de novo'),
    )!;
    botao.click();
    http.expectOne('/api/projetos/3/resumo-semanal').flush(RESUMO);
  });
});
