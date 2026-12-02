-- Histórico de alterações (auditoria): quem fez o quê e quando em cada projeto.
-- "tarefa_id" não tem chave estrangeira de propósito: o registro da exclusão de uma tarefa precisa sobreviver a ela.
-- "referencia" guarda o nome do alvo no momento da ação (título da tarefa, nome do quadro, nome do membro).
-- Excluir o projeto exclui junto o histórico dele.
CREATE TABLE historico (
    id          BIGSERIAL    PRIMARY KEY,
    projeto_id  BIGINT       NOT NULL REFERENCES projetos (id) ON DELETE CASCADE,
    tarefa_id   BIGINT,
    usuario_id  BIGINT       REFERENCES usuarios (id) ON DELETE SET NULL,
    acao        VARCHAR(40)  NOT NULL,
    referencia  VARCHAR(200),
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_historico_projeto ON historico (projeto_id, criado_em DESC, id DESC);
CREATE INDEX idx_historico_tarefa ON historico (tarefa_id, criado_em DESC, id DESC);

-- Campos alterados em cada registro do histórico, com o valor antes e depois.
CREATE TABLE historico_mudancas (
    historico_id   BIGINT       NOT NULL REFERENCES historico (id) ON DELETE CASCADE,
    ordem          INTEGER      NOT NULL,
    campo          VARCHAR(40)  NOT NULL,
    valor_anterior VARCHAR(500),
    valor_novo     VARCHAR(500),

    PRIMARY KEY (historico_id, ordem)
);
