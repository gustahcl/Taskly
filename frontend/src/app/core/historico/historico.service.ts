import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { Pagina } from '../projetos/projetos.models';
import { Alteracao } from './historico.models';

/** Histórico de alterações, sempre do mais recente para o mais antigo. */
@Injectable({ providedIn: 'root' })
export class HistoricoService {
  private readonly http = inject(HttpClient);

  daTarefa(tarefaId: number): Observable<Alteracao[]> {
    return this.http.get<Alteracao[]>(`/api/tarefas/${tarefaId}/historico`);
  }

  doProjeto(projetoId: number, pagina: number, tamanho: number): Observable<Pagina<Alteracao>> {
    const params = new HttpParams().set('page', pagina).set('size', tamanho);
    return this.http.get<Pagina<Alteracao>>(`/api/projetos/${projetoId}/historico`, { params });
  }
}
