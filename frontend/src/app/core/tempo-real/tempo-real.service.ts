import { inject, Injectable, InjectionToken, signal } from '@angular/core';
import { Client, ReconnectionTimeMode, StompConfig, StompSubscription } from '@stomp/stompjs';
import { firstValueFrom, Observable, Subscriber } from 'rxjs';

import { AuthService } from '../auth/auth.service';

export type EstadoConexao = 'desconectado' | 'conectando' | 'conectado' | 'reconectando';

export type TipoEventoQuadro =
  | 'TAREFA_CRIADA'
  | 'TAREFA_ATUALIZADA'
  | 'TAREFA_MOVIDA'
  | 'TAREFA_EXCLUIDA'
  | 'COMENTARIOS_ALTERADOS'
  | 'QUADRO_ALTERADO'
  | 'QUADRO_EXCLUIDO';

/** O que a API publica quando algo muda num quadro. Só traz ids: o quadro é buscado de novo pela API. */
export interface EventoQuadro {
  tipo: TipoEventoQuadro;
  quadroId: number;
  tarefaId: number | null;
  usuarioId: number;
}

/**
 * Além dos eventos da API, quem assina recebe {@code RESSINCRONIZAR} depois de uma reconexão:
 * o que aconteceu enquanto a conexão estava caída não chega mais, então é hora de recarregar.
 */
export type AvisoQuadro = EventoQuadro | { tipo: 'RESSINCRONIZAR' };

/** Cria o cliente STOMP; os testes trocam por um falso. */
export const CRIAR_CLIENTE_STOMP = new InjectionToken<(config: StompConfig) => Client>('CRIAR_CLIENTE_STOMP', {
  providedIn: 'root',
  factory: () => (config) => new Client(config),
});

const TOPICO_QUADROS = '/topic/quadros/';
/** Renova o access token antes de conectar se ele vence em menos que isso. */
const MARGEM_EXPIRACAO_MS = 30_000;

/**
 * Uma única conexão STOMP (em /api/ws) compartilhada pela aplicação. Ela abre quando alguém assina
 * um quadro e fecha quando a última assinatura termina. Se cair, o cliente tenta de novo com espera
 * crescente (1 s, 2 s, 4 s... até 30 s), renova o token se preciso e refaz as assinaturas.
 */
@Injectable({ providedIn: 'root' })
export class TempoRealService {
  private readonly auth = inject(AuthService);
  private readonly criarCliente = inject(CRIAR_CLIENTE_STOMP);

  private readonly _estado = signal<EstadoConexao>('desconectado');
  readonly estado = this._estado.asReadonly();

  private cliente: Client | null = null;
  private jaConectou = false;
  /** Quem está ouvindo cada canal, e a assinatura no broker que alimenta esse canal. */
  private readonly ouvintes = new Map<string, Set<Subscriber<AvisoQuadro>>>();
  private readonly assinaturas = new Map<string, StompSubscription>();

  /** Eventos do quadro enquanto houver alguém inscrito no Observable. */
  quadro(quadroId: number): Observable<AvisoQuadro> {
    const destino = TOPICO_QUADROS + quadroId;
    return new Observable<AvisoQuadro>((ouvinte) => {
      let doCanal = this.ouvintes.get(destino);
      if (!doCanal) {
        doCanal = new Set();
        this.ouvintes.set(destino, doCanal);
        this.assinarNoBroker(destino);
      }
      doCanal.add(ouvinte);
      this.ligar();

      return () => {
        doCanal.delete(ouvinte);
        if (doCanal.size === 0) {
          this.ouvintes.delete(destino);
          if (this.cliente?.connected) {
            this.assinaturas.get(destino)?.unsubscribe();
          }
          this.assinaturas.delete(destino);
        }
        if (this.ouvintes.size === 0) {
          this.desligar();
        }
      };
    });
  }

  private ligar(): void {
    if (this.cliente) {
      return;
    }
    this.jaConectou = false;
    this._estado.set('conectando');
    const protocolo = location.protocol === 'https:' ? 'wss:' : 'ws:';
    this.cliente = this.criarCliente({
      brokerURL: `${protocolo}//${location.host}/api/ws`,
      reconnectDelay: 1_000,
      reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
      maxReconnectDelay: 30_000,
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      beforeConnect: (cliente) => this.prepararConexao(cliente),
      onConnect: () => this.aoConectar(),
      onWebSocketClose: () => {
        if (this.cliente) {
          this._estado.set(this.jaConectou ? 'reconectando' : 'conectando');
        }
      },
    });
    this.cliente.activate();
  }

  private desligar(): void {
    const cliente = this.cliente;
    this.cliente = null;
    this.assinaturas.clear();
    this._estado.set('desconectado');
    void cliente?.deactivate();
  }

  /** Coloca no CONNECT um access token válido, renovando-o se estiver para vencer. */
  private async prepararConexao(cliente: Client): Promise<void> {
    let token = this.auth.accessToken;
    if (this.auth.refreshToken && (!token || expiraEmBreve(token))) {
      try {
        token = await firstValueFrom(this.auth.renovar());
      } catch {
        // Segue com o token atual: o servidor recusa e o cliente tenta de novo mais tarde.
      }
    }
    cliente.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {};
  }

  private aoConectar(): void {
    this._estado.set('conectado');
    // As assinaturas morrem com a conexão anterior: refaz todas.
    this.assinaturas.clear();
    this.ouvintes.forEach((_, destino) => this.assinarNoBroker(destino));
    if (this.jaConectou) {
      this.ouvintes.forEach((doCanal) => doCanal.forEach((o) => o.next({ tipo: 'RESSINCRONIZAR' })));
    }
    this.jaConectou = true;
  }

  private assinarNoBroker(destino: string): void {
    if (!this.cliente?.connected) {
      return; // assina quando a conexão abrir
    }
    const assinatura = this.cliente.subscribe(destino, (mensagem) => {
      const evento = JSON.parse(mensagem.body) as EventoQuadro;
      this.ouvintes.get(destino)?.forEach((o) => o.next(evento));
    });
    this.assinaturas.set(destino, assinatura);
  }
}

/** Lê o {@code exp} do JWT sem validar a assinatura (isso é papel do servidor). */
export function expiraEmBreve(token: string, agora = Date.now()): boolean {
  try {
    const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const { exp } = JSON.parse(atob(base64)) as { exp?: number };
    return typeof exp === 'number' && exp * 1000 - agora < MARGEM_EXPIRACAO_MS;
  } catch {
    return false;
  }
}
