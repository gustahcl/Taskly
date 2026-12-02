import {
  NOMES_PAPEL,
  NOMES_PRIORIDADE,
  NOMES_STATUS,
  PapelProjeto,
  Prioridade,
  StatusProjeto,
} from '../projetos/projetos.models';
import { AcaoHistorico, Alteracao, Mudanca } from './historico.models';

/** Texto pronto para exibir um item do histórico (o autor é mostrado à parte). */
export interface DescricaoAlteracao {
  icone: string;
  /** Ex.: `moveu "Login" de A fazer para Em andamento`. */
  frase: string;
  /** Uma linha por campo alterado, ex.: `Prioridade: Média → Alta`. */
  detalhes: string[];
}

const ICONES: Record<AcaoHistorico, string> = {
  PROJETO_CRIADO: 'folder',
  PROJETO_ATUALIZADO: 'edit_note',
  MEMBRO_ADICIONADO: 'person_add',
  PAPEL_ALTERADO: 'manage_accounts',
  MEMBRO_REMOVIDO: 'person_remove',
  QUADRO_CRIADO: 'view_kanban',
  QUADRO_RENOMEADO: 'drive_file_rename_outline',
  QUADRO_EXCLUIDO: 'delete',
  TAREFA_CRIADA: 'add_task',
  TAREFA_ATUALIZADA: 'edit',
  TAREFA_MOVIDA: 'swap_horiz',
  TAREFA_EXCLUIDA: 'delete',
  COMENTARIO_ADICIONADO: 'chat_bubble_outline',
  COMENTARIO_EXCLUIDO: 'speaker_notes_off',
};

const NOMES_CAMPO: Record<string, string> = {
  titulo: 'Título',
  descricao: 'Descrição',
  responsavel: 'Responsável',
  prioridade: 'Prioridade',
  prazo: 'Prazo',
  nome: 'Nome',
  cliente: 'Cliente',
  dataInicio: 'Início',
  dataFim: 'Fim',
  status: 'Status',
  papel: 'Papel',
  coluna: 'Coluna',
};

/**
 * Descreve uma alteração em português.
 * @param naTarefa `true` quando exibida dentro da própria tarefa: aí o título dela fica implícito.
 */
export function descreverAlteracao(alteracao: Alteracao, naTarefa = false): DescricaoAlteracao {
  const ref = alteracao.referencia ?? '';
  const tarefa = naTarefa ? 'a tarefa' : `a tarefa "${ref}"`;
  const em = naTarefa ? '' : ` em "${ref}"`;
  const mudanca = (campo: string) => alteracao.mudancas.find((m) => m.campo === campo);
  const coluna = mudanca('coluna');
  const papel = mudanca('papel');
  const comentario = mudanca('comentario');

  let frase: string;
  let detalhes: string[] = [];
  switch (alteracao.acao) {
    case 'PROJETO_CRIADO':
      frase = 'criou o projeto';
      break;
    case 'PROJETO_ATUALIZADO':
      frase = 'editou o projeto';
      detalhes = alteracao.mudancas.map(detalhar);
      break;
    case 'MEMBRO_ADICIONADO':
      frase =
        `adicionou ${ref} ao projeto` +
        (papel?.novo ? ` como ${formatar('papel', papel.novo)}` : '');
      break;
    case 'PAPEL_ALTERADO':
      frase = `mudou o papel de ${ref} de ${formatar('papel', papel?.anterior)} para ${formatar('papel', papel?.novo)}`;
      break;
    case 'MEMBRO_REMOVIDO':
      frase = `removeu ${ref} do projeto`;
      break;
    case 'QUADRO_CRIADO':
      frase = `criou o quadro "${ref}"`;
      break;
    case 'QUADRO_RENOMEADO':
      frase = `renomeou o quadro "${mudanca('nome')?.anterior ?? ''}" para "${ref}"`;
      break;
    case 'QUADRO_EXCLUIDO':
      frase = `excluiu o quadro "${ref}"`;
      break;
    case 'TAREFA_CRIADA':
      frase = `criou ${tarefa}` + (coluna?.novo ? ` em ${coluna.novo}` : '');
      break;
    case 'TAREFA_ATUALIZADA':
      frase = `editou ${tarefa}`;
      detalhes = alteracao.mudancas.map(detalhar);
      break;
    case 'TAREFA_MOVIDA':
      frase = `moveu ${naTarefa ? 'a tarefa' : `"${ref}"`} de ${coluna?.anterior ?? '?'} para ${coluna?.novo ?? '?'}`;
      break;
    case 'TAREFA_EXCLUIDA':
      frase = `excluiu ${tarefa}`;
      break;
    case 'COMENTARIO_ADICIONADO':
      frase = `comentou${em}`;
      detalhes = comentario?.novo ? [`“${comentario.novo}”`] : [];
      break;
    case 'COMENTARIO_EXCLUIDO':
      frase = `excluiu um comentário${em}`;
      break;
    default:
      frase = 'fez uma alteração';
  }
  return { icone: ICONES[alteracao.acao] ?? 'history', frase, detalhes };
}

/** Uma linha "Campo: antes → depois"; textos longos (descrição) aparecem só como "alterada". */
function detalhar(mudanca: Mudanca): string {
  const nome = NOMES_CAMPO[mudanca.campo] ?? mudanca.campo;
  if (mudanca.anterior === null && mudanca.novo === null) {
    return `${nome} alterada`;
  }
  return `${nome}: ${formatar(mudanca.campo, mudanca.anterior)} → ${formatar(mudanca.campo, mudanca.novo)}`;
}

/** Converte o valor guardado no histórico para exibição. */
export function formatar(campo: string, valor: string | null | undefined): string {
  if (valor === null || valor === undefined || valor === '') {
    return campo === 'responsavel' ? 'ninguém' : '—';
  }
  switch (campo) {
    case 'prioridade':
      return NOMES_PRIORIDADE[valor as Prioridade] ?? valor;
    case 'status':
      return NOMES_STATUS[valor as StatusProjeto] ?? valor;
    case 'papel':
      return NOMES_PAPEL[valor as PapelProjeto] ?? valor;
    case 'prazo':
    case 'dataInicio':
    case 'dataFim': {
      const [ano, mes, dia] = valor.split('-');
      return dia ? `${dia}/${mes}/${ano}` : valor;
    }
    default:
      return valor;
  }
}
