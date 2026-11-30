import { Prioridade } from '../projetos/projetos.models';

export interface ResumoDashboard {
  projetos: number;
  tarefas: number;
  concluidas: number;
  atrasadas: number;
  minutosNoPeriodo: number;
}

/** O status é o nome da coluna do kanban. */
export interface TarefasPorStatus {
  status: string;
  quantidade: number;
}

export interface HorasPorProjeto {
  projetoId: number;
  nome: string;
  cliente: string | null;
  minutos: number;
}

export interface HorasNoDia {
  /** yyyy-MM-dd */
  data: string;
  minutos: number;
}

export interface TarefaAtrasada {
  id: number;
  titulo: string;
  prazo: string;
  diasDeAtraso: number;
  prioridade: Prioridade;
  coluna: string;
  quadroId: number;
  projetoId: number;
  projetoNome: string;
  responsavel: string | null;
}

export interface Dashboard {
  inicio: string;
  fim: string;
  projetoId: number | null;
  resumo: ResumoDashboard;
  tarefasPorStatus: TarefasPorStatus[];
  horasPorProjeto: HorasPorProjeto[];
  horasPorDia: HorasNoDia[];
  atrasadas: TarefaAtrasada[];
}

export interface FiltroDashboard {
  inicio: string;
  fim: string;
  projetoId?: number | null;
}
