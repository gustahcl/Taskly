import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { Dashboard, FiltroDashboard } from './dashboard.models';

/** Arquivo baixado da API: conteúdo e o nome sugerido pelo servidor. */
export interface Arquivo {
  nome: string;
  conteudo: Blob;
}

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  carregar(filtro: FiltroDashboard): Observable<Dashboard> {
    return this.http.get<Dashboard>('/api/dashboard', { params: parametros(filtro) });
  }

  /**
   * Relatório de horas em CSV. Vem pelo HttpClient (e não por um link direto) porque a rota exige o token
   * que o interceptor coloca no cabeçalho.
   */
  relatorioCsv(filtro: FiltroDashboard): Observable<Arquivo> {
    return this.http
      .get('/api/apontamentos/relatorio.csv', { params: parametros(filtro), responseType: 'blob', observe: 'response' })
      .pipe(
        map((resposta) => ({
          nome: nomeDoArquivo(resposta.headers.get('Content-Disposition')) ?? `horas_${filtro.inicio}_a_${filtro.fim}.csv`,
          conteudo: resposta.body ?? new Blob(),
        })),
      );
  }
}

function parametros(filtro: FiltroDashboard): HttpParams {
  let params = new HttpParams().set('inicio', filtro.inicio).set('fim', filtro.fim);
  if (filtro.projetoId) {
    params = params.set('projetoId', filtro.projetoId);
  }
  return params;
}

/** Lê o filename de um cabeçalho Content-Disposition. */
export function nomeDoArquivo(contentDisposition: string | null): string | null {
  const encontrado = contentDisposition?.match(/filename="?([^";]+)"?/);
  return encontrado ? encontrado[1] : null;
}

/** Dispara o download de um arquivo no navegador. */
export function salvarArquivo(arquivo: Arquivo): void {
  const url = URL.createObjectURL(arquivo.conteudo);
  const link = document.createElement('a');
  link.href = url;
  link.download = arquivo.nome;
  link.click();
  URL.revokeObjectURL(url);
}
