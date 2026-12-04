import { Prioridade } from '../projetos/projetos.models';

/** Números dos últimos 7 dias de um projeto (GET /api/projetos/{id}/resumo-semanal/dados). */
export interface DadosDaSemana {
  projetoId: number;
  projeto: string;
  cliente: string | null;
  inicio: string;
  fim: string;
  tarefasPorStatus: { status: string; quantidade: number }[];
  tarefasCriadas: number;
  concluidas: { id: number; titulo: string; responsavel: string | null; concluidaEm: string }[];
  atrasadas: {
    id: number;
    titulo: string;
    prazo: string;
    diasDeAtraso: number;
    prioridade: Prioridade;
    coluna: string;
    responsavel: string | null;
  }[];
  minutos: number;
  horasPorPessoa: { nome: string; minutos: number }[];
}

/** Resumo gerado pela IA, em Markdown, com os dados que o originaram. */
export interface ResumoSemanal {
  dados: DadosDaSemana;
  texto: string;
  geradoEm: string;
}
