import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { DadosDaSemana, ResumoSemanal } from './resumo.models';

/** Resumo semanal do projeto: os números da semana e o texto gerado pela IA. */
@Injectable({ providedIn: 'root' })
export class ResumoService {
  private readonly http = inject(HttpClient);

  dados(projetoId: number): Observable<DadosDaSemana> {
    return this.http.get<DadosDaSemana>(`/api/projetos/${projetoId}/resumo-semanal/dados`);
  }

  gerar(projetoId: number): Observable<ResumoSemanal> {
    return this.http.post<ResumoSemanal>(`/api/projetos/${projetoId}/resumo-semanal`, null);
  }
}
