import { descreverAlteracao, formatar } from './historico';
import { Alteracao } from './historico.models';

function alteracao(parcial: Partial<Alteracao>): Alteracao {
  return {
    id: 1,
    acao: 'TAREFA_CRIADA',
    usuario: { id: 1, nome: 'Cora', email: 'cora@taskly.dev' },
    tarefaId: 7,
    referencia: 'Login social',
    mudancas: [],
    criadoEm: '2026-12-02T15:00:00Z',
    ...parcial,
  };
}

describe('descreverAlteracao', () => {
  it('descreve a edição campo a campo, com valores legíveis', () => {
    const descricao = descreverAlteracao(
      alteracao({
        acao: 'TAREFA_ATUALIZADA',
        mudancas: [
          { campo: 'prioridade', anterior: 'MEDIA', novo: 'URGENTE' },
          { campo: 'prazo', anterior: null, novo: '2026-12-20' },
          { campo: 'responsavel', anterior: 'Gil', novo: null },
          { campo: 'descricao', anterior: null, novo: null },
        ],
      }),
    );

    expect(descricao.frase).toBe('editou a tarefa "Login social"');
    expect(descricao.detalhes).toEqual([
      'Prioridade: Média → Urgente',
      'Prazo: — → 20/12/2026',
      'Responsável: Gil → ninguém',
      'Descrição alterada',
    ]);
  });

  it('omite o título quando exibido dentro da própria tarefa', () => {
    const movida = alteracao({
      acao: 'TAREFA_MOVIDA',
      mudancas: [{ campo: 'coluna', anterior: 'A fazer', novo: 'Em andamento' }],
    });

    expect(descreverAlteracao(movida).frase).toBe(
      'moveu "Login social" de A fazer para Em andamento',
    );
    expect(descreverAlteracao(movida, true).frase).toBe(
      'moveu a tarefa de A fazer para Em andamento',
    );
    expect(descreverAlteracao(alteracao({ acao: 'COMENTARIO_EXCLUIDO' }), true).frase).toBe(
      'excluiu um comentário',
    );
  });

  it('descreve ações no projeto, nos membros e nos quadros', () => {
    const papel = descreverAlteracao(
      alteracao({
        acao: 'PAPEL_ALTERADO',
        tarefaId: null,
        referencia: 'Cora',
        mudancas: [{ campo: 'papel', anterior: 'COLABORADOR', novo: 'GESTOR' }],
      }),
    );
    const quadro = descreverAlteracao(
      alteracao({
        acao: 'QUADRO_RENOMEADO',
        tarefaId: null,
        referencia: 'Sprint 2',
        mudancas: [{ campo: 'nome', anterior: 'Sprint 1', novo: 'Sprint 2' }],
      }),
    );

    expect(papel.frase).toBe('mudou o papel de Cora de Colaborador para Gestor');
    expect(papel.icone).toBe('manage_accounts');
    expect(quadro.frase).toBe('renomeou o quadro "Sprint 1" para "Sprint 2"');
  });

  it('mostra o texto do comentário como detalhe', () => {
    const comentou = descreverAlteracao(
      alteracao({
        acao: 'COMENTARIO_ADICIONADO',
        mudancas: [{ campo: 'comentario', anterior: null, novo: 'Bora' }],
      }),
    );

    expect(comentou.frase).toBe('comentou em "Login social"');
    expect(comentou.detalhes).toEqual(['“Bora”']);
  });
});

describe('formatar', () => {
  it('traduz status e mantém valores desconhecidos', () => {
    expect(formatar('status', 'EM_ANDAMENTO')).toBe('Em andamento');
    expect(formatar('cliente', 'ACME')).toBe('ACME');
    expect(formatar('cliente', null)).toBe('—');
  });
});
