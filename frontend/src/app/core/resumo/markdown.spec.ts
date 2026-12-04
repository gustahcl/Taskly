import { interpretarMarkdown } from './markdown';

describe('interpretarMarkdown', () => {
  it('separa parágrafos, títulos e listas', () => {
    const texto =
      'Semana boa,\ncom duas entregas.\n\n### Entregas\n- **Deploy** (Cora)\n* Login\n\nFim.';

    expect(interpretarMarkdown(texto)).toEqual([
      { tipo: 'paragrafo', trechos: [{ texto: 'Semana boa, com duas entregas.', negrito: false }] },
      { tipo: 'titulo', trechos: [{ texto: 'Entregas', negrito: false }] },
      {
        tipo: 'lista',
        itens: [
          [
            { texto: 'Deploy', negrito: true },
            { texto: ' (Cora)', negrito: false },
          ],
          [{ texto: 'Login', negrito: false }],
        ],
      },
      { tipo: 'paragrafo', trechos: [{ texto: 'Fim.', negrito: false }] },
    ]);
  });

  it('mantém HTML e asteriscos soltos como texto', () => {
    expect(interpretarMarkdown('<b>oi</b> 2 ** 3')).toEqual([
      { tipo: 'paragrafo', trechos: [{ texto: '<b>oi</b> 2 ** 3', negrito: false }] },
    ]);
  });

  it('texto vazio não gera blocos', () => {
    expect(interpretarMarkdown('\r\n  \n')).toEqual([]);
  });
});
