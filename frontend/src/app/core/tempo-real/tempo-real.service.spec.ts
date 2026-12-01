import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Client, IFrame, IMessage, StompConfig } from '@stomp/stompjs';
import { Subscription } from 'rxjs';
import { vi } from 'vitest';

import { salvarSessao, tokens } from '../auth/testing';
import { AvisoQuadro, CRIAR_CLIENTE_STOMP, expiraEmBreve, TempoRealService } from './tempo-real.service';

/** Cliente STOMP de mentira: a conexão abre e cai quando o teste manda. */
class ClienteFalso {
  connected = false;
  connectHeaders: Record<string, string> = {};
  readonly activate = vi.fn();
  readonly deactivate = vi.fn(async () => undefined);
  readonly assinaturas: { destino: string; callback: (m: IMessage) => void; unsubscribe: ReturnType<typeof vi.fn> }[] =
    [];

  constructor(readonly config: StompConfig) {}

  subscribe(destino: string, callback: (m: IMessage) => void) {
    const assinatura = { destino, callback, unsubscribe: vi.fn() };
    this.assinaturas.push(assinatura);
    return { id: String(this.assinaturas.length), unsubscribe: assinatura.unsubscribe };
  }

  conectar(): void {
    this.connected = true;
    this.config.onConnect!({} as IFrame);
  }

  cair(): void {
    this.connected = false;
    this.config.onWebSocketClose!({} as CloseEvent);
  }

  publicar(destino: string, corpo: object): void {
    this.assinaturas
      .filter((a) => a.destino === destino)
      .forEach((a) => a.callback({ body: JSON.stringify(corpo) } as IMessage));
  }
}

/** JWT só com o payload que importa (o front não valida a assinatura). */
function jwt(expiraEmSegundos: number): string {
  const payload = btoa(JSON.stringify({ sub: '1', exp: Math.floor(Date.now() / 1000) + expiraEmSegundos }));
  return `cabecalho.${payload}.assinatura`;
}

describe('TempoRealService', () => {
  let service: TempoRealService;
  let clientes: ClienteFalso[];
  let assinatura: Subscription | undefined;

  beforeEach(() => {
    localStorage.clear();
    clientes = [];
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: CRIAR_CLIENTE_STOMP,
          useValue: (config: StompConfig) => {
            const cliente = new ClienteFalso(config);
            clientes.push(cliente);
            return cliente as unknown as Client;
          },
        },
      ],
    });
    service = TestBed.inject(TempoRealService);
  });

  afterEach(() => assinatura?.unsubscribe());

  function ouvir(quadroId: number): AvisoQuadro[] {
    const recebidos: AvisoQuadro[] = [];
    assinatura = service.quadro(quadroId).subscribe((aviso) => recebidos.push(aviso));
    return recebidos;
  }

  it('abre a conexão ao assinar um quadro e entrega os eventos do canal dele', () => {
    const recebidos = ouvir(7);
    const cliente = clientes[0];

    expect(cliente.activate).toHaveBeenCalled();
    expect(cliente.config.brokerURL).toMatch(/^wss?:\/\/.+\/api\/ws$/);
    expect(service.estado()).toBe('conectando');

    cliente.conectar();
    expect(service.estado()).toBe('conectado');
    expect(cliente.assinaturas.map((a) => a.destino)).toEqual(['/topic/quadros/7']);

    cliente.publicar('/topic/quadros/7', { tipo: 'TAREFA_MOVIDA', quadroId: 7, tarefaId: 3, usuarioId: 2 });
    expect(recebidos).toEqual([{ tipo: 'TAREFA_MOVIDA', quadroId: 7, tarefaId: 3, usuarioId: 2 }]);
  });

  it('depois de uma queda, refaz a assinatura e pede para recarregar', () => {
    const recebidos = ouvir(7);
    const cliente = clientes[0];
    cliente.conectar();

    cliente.cair();
    expect(service.estado()).toBe('reconectando');

    cliente.conectar();
    expect(service.estado()).toBe('conectado');
    expect(cliente.assinaturas.map((a) => a.destino)).toEqual(['/topic/quadros/7', '/topic/quadros/7']);
    expect(recebidos).toEqual([{ tipo: 'RESSINCRONIZAR' }]);
  });

  it('fecha a conexão quando a última assinatura termina', () => {
    ouvir(7);
    const cliente = clientes[0];
    cliente.conectar();

    assinatura!.unsubscribe();

    expect(cliente.assinaturas[0].unsubscribe).toHaveBeenCalled();
    expect(cliente.deactivate).toHaveBeenCalled();
    expect(service.estado()).toBe('desconectado');
  });

  it('manda o access token no CONNECT', async () => {
    const token = jwt(600);
    localStorage.setItem('taskly.accessToken', token);
    ouvir(7);
    const cliente = clientes[0];

    await cliente.config.beforeConnect!(cliente as unknown as Client);

    expect(cliente.connectHeaders).toEqual({ Authorization: `Bearer ${token}` });
  });

  it('renova o access token antes de conectar se ele estiver vencendo', async () => {
    salvarSessao();
    localStorage.setItem('taskly.accessToken', jwt(5));
    ouvir(7);
    const cliente = clientes[0];
    const http = TestBed.inject(HttpTestingController);

    const preparando = cliente.config.beforeConnect!(cliente as unknown as Client);
    http.expectOne('/api/auth/refresh').flush(tokens('novo'));
    await preparando;

    expect(cliente.connectHeaders).toEqual({ Authorization: 'Bearer access-novo' });
  });

  it('identifica tokens que vencem em menos de 30 segundos', () => {
    expect(expiraEmBreve(jwt(10))).toBe(true);
    expect(expiraEmBreve(jwt(600))).toBe(false);
    expect(expiraEmBreve('nao-e-jwt')).toBe(false);
  });
});
