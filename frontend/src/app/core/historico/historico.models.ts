import { UsuarioResumo } from '../projetos/projetos.models';

export type AcaoHistorico =
  | 'PROJETO_CRIADO'
  | 'PROJETO_ATUALIZADO'
  | 'MEMBRO_ADICIONADO'
  | 'PAPEL_ALTERADO'
  | 'MEMBRO_REMOVIDO'
  | 'QUADRO_CRIADO'
  | 'QUADRO_RENOMEADO'
  | 'QUADRO_EXCLUIDO'
  | 'TAREFA_CRIADA'
  | 'TAREFA_ATUALIZADA'
  | 'TAREFA_MOVIDA'
  | 'TAREFA_EXCLUIDA'
  | 'COMENTARIO_ADICIONADO'
  | 'COMENTARIO_EXCLUIDO';

/** Campo alterado. Datas vêm como yyyy-MM-dd e enums pelo nome; `null` quando vazio (ou não guardado). */
export interface Mudanca {
  campo: string;
  anterior: string | null;
  novo: string | null;
}

/** Um item do histórico de alterações. */
export interface Alteracao {
  id: number;
  acao: AcaoHistorico;
  /** `null` se a conta de quem fez a alteração não existe mais. */
  usuario: UsuarioResumo | null;
  tarefaId: number | null;
  /** Nome do alvo no momento da ação: título da tarefa, nome do quadro ou do membro. */
  referencia: string | null;
  mudancas: Mudanca[];
  criadoEm: string;
}
