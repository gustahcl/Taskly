/** Trecho de texto, em negrito ou não. */
export interface Trecho {
  texto: string;
  negrito: boolean;
}

export type Bloco =
  | { tipo: 'titulo'; trechos: Trecho[] }
  | { tipo: 'paragrafo'; trechos: Trecho[] }
  | { tipo: 'lista'; itens: Trecho[][] };

/**
 * Interpreta o pequeno subconjunto de Markdown que o resumo usa: títulos (#), listas (- ou *), parágrafos e
 * **negrito**. O resultado é renderizado pelo template, sem innerHTML, então nenhum HTML do texto é executado.
 */
export function interpretarMarkdown(texto: string): Bloco[] {
  const blocos: Bloco[] = [];
  let paragrafo: string[] = [];
  let lista: Trecho[][] | null = null;

  const fecharParagrafo = () => {
    if (paragrafo.length) {
      blocos.push({ tipo: 'paragrafo', trechos: trechos(paragrafo.join(' ')) });
      paragrafo = [];
    }
  };
  const fecharLista = () => {
    if (lista) {
      blocos.push({ tipo: 'lista', itens: lista });
      lista = null;
    }
  };

  for (const bruta of texto.replace(/\r\n/g, '\n').split('\n')) {
    const linha = bruta.trim();
    const titulo = /^#{1,6}\s+(.*)$/.exec(linha);
    const item = /^[-*]\s+(.*)$/.exec(linha);
    if (!linha) {
      fecharParagrafo();
      fecharLista();
    } else if (titulo) {
      fecharParagrafo();
      fecharLista();
      blocos.push({ tipo: 'titulo', trechos: trechos(titulo[1]) });
    } else if (item) {
      fecharParagrafo();
      (lista ??= []).push(trechos(item[1]));
    } else {
      fecharLista();
      paragrafo.push(linha);
    }
  }
  fecharParagrafo();
  fecharLista();
  return blocos;
}

/** Separa os trechos em **negrito**; um "**" sem par fica como texto. */
function trechos(texto: string): Trecho[] {
  const partes = texto.split(/\*\*(.+?)\*\*/);
  return partes
    .map((parte, i) => ({ texto: parte, negrito: i % 2 === 1 }))
    .filter((t) => t.texto.length > 0);
}
