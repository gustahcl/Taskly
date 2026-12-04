# Taskly: back-end

API REST em Spring Boot 4 (Java 17).

## Executar

Suba o banco a partir da raiz (`docker compose up -d`) e rode:

```bash
./mvnw spring-boot:run
```

Documentação da API: http://localhost:8080/swagger-ui.html (OpenAPI em `/v3/api-docs`).

Imagem Docker: `docker build -t taskly-api .` (build multi-stage; a imagem final só tem a JRE 17 e o jar,
roda com usuário sem privilégios e tem healthcheck em `/actuator/health`).

## Variáveis de ambiente

| Variável | Padrão | Descrição |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | `localhost`, `5432`, `taskly`, `taskly`, `taskly` | Conexão com o PostgreSQL |
| `SERVER_PORT` | `8080` | Porta da API |
| `JWT_SECRET` | segredo de desenvolvimento | Segredo HMAC dos tokens (mínimo de 32 bytes). **Obrigatório em produção** |
| `JWT_ACCESS_VALIDADE` | `15m` | Validade do access token |
| `JWT_REFRESH_VALIDADE` | `7d` | Validade do refresh token |
| `TASKLY_ADMIN_EMAIL`, `TASKLY_ADMIN_SENHA` | vazio | Se definidos, criam o primeiro ADMIN na subida |
| `TASKLY_HORAS_LIMITE_DIARIO` | `12h` | Máximo de horas que uma pessoa aponta num mesmo dia |
| `TASKLY_FUSO` | `America/Sao_Paulo` | Fuso usado para saber que dia é "hoje" no apontamento |
| `ANTHROPIC_API_KEY` | vazio | Chave da API da Anthropic para o resumo semanal. Sem ela, só a geração do resumo fica indisponível |
| `TASKLY_IA_MODELO` | `claude-opus-5-5` | Modelo usado no resumo semanal |
| `TASKLY_IA_TIMEOUT` | `2m` | Tempo máximo de espera pela resposta do modelo |

## Autenticação

A API é stateless. O login devolve um **access token** JWT (HS256, 15 min) e um **refresh token**
opaco (7 dias). O refresh token é de uso único: cada renovação devolve um par novo, e reapresentar um token
já usado revoga todas as sessões do usuário. No banco fica só o hash SHA-256 do refresh token.

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `POST` | `/api/auth/cadastro` | público | Cria um usuário com perfil MEMBRO |
| `POST` | `/api/auth/login` | público | Devolve access e refresh token |
| `POST` | `/api/auth/refresh` | público | Troca o refresh token por um par novo |
| `POST` | `/api/auth/logout` | público | Revoga o refresh token |
| `GET` | `/api/usuarios/me` | autenticado | Dados do usuário logado |
| `GET` | `/api/usuarios` | ADMIN | Lista os usuários |
| `PATCH` | `/api/usuarios/{id}/perfil` | ADMIN | Altera o perfil (ADMIN, GERENTE, MEMBRO) |
| `GET` | `/api/usuarios/busca?termo=` | autenticado | Até 10 usuários ativos por nome ou e-mail (para convidar a projetos) |

Envie o access token no header `Authorization: Bearer <token>`.

## Projetos e membros

Cada membro tem um papel no projeto, independente do perfil global: **GESTOR** (edita o projeto e
administra equipe, quadros e colunas) ou **COLABORADOR** (trabalha nas tarefas). Quem cria o projeto vira
gestor, e o projeto sempre mantém pelo menos um. ADMIN enxerga e administra todos os projetos; os demais
usuários só enxergam os projetos de que participam (para os outros, a API responde 404).

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/projetos` | autenticado | Lista paginada. Filtros: `status`, `busca` (nome ou cliente), `page`, `size`, `sort` |
| `POST` | `/api/projetos` | ADMIN, GERENTE | Cria o projeto |
| `GET` | `/api/projetos/{id}` | membro | Detalhes, membros e o seu papel |
| `PUT` | `/api/projetos/{id}` | gestor | Atualiza nome, descrição, cliente, datas e status |
| `DELETE` | `/api/projetos/{id}` | gestor | Exclui o projeto com quadros e tarefas |
| `GET` | `/api/projetos/{id}/membros` | membro | Lista os membros |
| `POST` | `/api/projetos/{id}/membros` | gestor | Adiciona um membro (`usuarioId`, `papel`) |
| `PATCH` | `/api/projetos/{id}/membros/{usuarioId}` | gestor | Altera o papel |
| `DELETE` | `/api/projetos/{id}/membros/{usuarioId}` | gestor | Remove o membro |

## Quadros, colunas e tarefas

Um projeto tem um ou mais quadros kanban. Um quadro novo já vem com as colunas *A fazer*, *Em andamento*
e *Concluído*. A ordem de colunas e tarefas é guardada em `posicao` (0 = primeira) e a API mantém as
posições contínuas a cada movimento.

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/projetos/{id}/quadros` | membro | Lista os quadros do projeto |
| `POST` | `/api/projetos/{id}/quadros` | gestor | Cria um quadro |
| `GET` | `/api/quadros/{id}` | membro | Quadro completo: colunas, tarefas e membros |
| `PUT` / `DELETE` | `/api/quadros/{id}` | gestor | Renomeia ou exclui o quadro |
| `POST` | `/api/quadros/{id}/colunas` | gestor | Adiciona uma coluna no fim |
| `PUT` | `/api/colunas/{id}` | gestor | Renomeia a coluna |
| `PATCH` | `/api/colunas/{id}/mover` | gestor | Muda a coluna de posição (`posicao`) |
| `DELETE` | `/api/colunas/{id}` | gestor | Exclui a coluna (precisa estar vazia) |
| `GET` | `/api/projetos/{id}/tarefas` | membro | Lista simples das tarefas de todos os quadros do projeto |
| `POST` | `/api/colunas/{id}/tarefas` | membro | Cria a tarefa no fim da coluna |
| `GET` / `PUT` | `/api/tarefas/{id}` | membro | Detalhes ou edição (título, descrição, responsável, prioridade, prazo) |
| `DELETE` | `/api/tarefas/{id}` | autor ou gestor | Exclui a tarefa |
| `PATCH` | `/api/tarefas/{id}/mover` | membro | Move para `colunaId` na `posicao` indicada (mesma coluna = reordenar) |
| `GET` / `POST` | `/api/tarefas/{id}/comentarios` | membro | Lista ou adiciona comentários |
| `DELETE` | `/api/comentarios/{id}` | autor ou ADMIN | Exclui o comentário |

O responsável por uma tarefa precisa ser membro do projeto. Prioridades: `BAIXA`, `MEDIA`, `ALTA` e `URGENTE`.

## Tempo real (WebSocket)

STOMP sobre WebSocket em `/api/ws` (sem SockJS). O handshake é público; a autenticação vai no frame
`CONNECT`, com o mesmo access token da API REST:

```
CONNECT
Authorization:Bearer <access token>
```

| Canal | Acesso | Conteúdo |
|---|---|---|
| `/topic/quadros/{id}` | membro do projeto | `{ tipo, quadroId, tarefaId, usuarioId }` a cada alteração no quadro |

Tipos: `TAREFA_CRIADA`, `TAREFA_ATUALIZADA`, `TAREFA_MOVIDA`, `TAREFA_EXCLUIDA`, `COMENTARIOS_ALTERADOS`,
`QUADRO_ALTERADO` (quadro renomeado ou colunas alteradas) e `QUADRO_EXCLUIDO`. Os eventos saem só depois
do commit e trazem apenas ids: o cliente busca o quadro de novo por `GET /api/quadros/{id}`. Assinar um
quadro de outro projeto ou enviar `SEND` encerra a conexão com um frame `ERROR`. O servidor manda
heartbeats a cada 10 s.

## Histórico de alterações

Auditoria gravada na mesma transação da alteração (se ela for desfeita, o registro também é). Cada
registro traz quem fez, quando, a ação e os campos alterados com o valor antes e depois.

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/tarefas/{id}/historico` | membro | Linha do tempo da tarefa, da mais recente para a mais antiga |
| `GET` | `/api/projetos/{id}/historico?page=&size=` | membro | Atividade do projeto inteiro, paginada (20 por página) |

Ações: `PROJETO_CRIADO`, `PROJETO_ATUALIZADO`, `MEMBRO_ADICIONADO`, `PAPEL_ALTERADO`, `MEMBRO_REMOVIDO`,
`QUADRO_CRIADO`, `QUADRO_RENOMEADO`, `QUADRO_EXCLUIDO`, `TAREFA_CRIADA`, `TAREFA_ATUALIZADA`,
`TAREFA_MOVIDA`, `TAREFA_EXCLUIDA`, `COMENTARIO_ADICIONADO` e `COMENTARIO_EXCLUIDO`.

- `referencia` guarda o nome do alvo no momento da ação (título da tarefa, nome do quadro ou do membro),
  e `tarefa_id` não tem chave estrangeira: o registro sobrevive à exclusão da tarefa ou do quadro.
- Em `mudancas`, datas vão em ISO (`2026-12-20`) e enums pelo nome (`ALTA`). A descrição registra só que
  mudou, sem os textos; valores longos são cortados em 500 caracteres.
- Editar sem mudar nada e reordenar dentro da mesma coluna não geram registro.
- Excluir o projeto exclui o histórico dele.

## Resumo semanal com IA

Resumo dos últimos 7 dias do projeto (hoje incluído, no fuso de `TASKLY_FUSO`), escrito por um modelo de
linguagem a partir dos números da semana. Os dados são montados pela API e enviados ao modelo com a
instrução de usar só o que foi fornecido.

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/projetos/{id}/resumo-semanal/dados` | membro | Números da semana, sem chamar a IA |
| `POST` | `/api/projetos/{id}/resumo-semanal` | membro | Gera o texto (Markdown) e devolve junto com os dados |

- **Concluídas:** tarefas movidas para a última coluna do quadro dentro do período (o momento vem do
  histórico) e que continuam lá. Tarefa que voltou para outra coluna não conta.
- **Atrasadas** e **tarefas por coluna** refletem a situação atual; **criadas** e **horas por pessoa**
  são do período.
- A chamada ao modelo acontece fora da transação do banco. Sem `ANTHROPIC_API_KEY`, ou se o modelo falhar
  ou recusar o pedido, a geração responde `503` com a mensagem no `detail`; os dados continuam disponíveis.
- Se o modelo recusar o pedido, a própria API da Anthropic tenta de novo com um modelo alternativo
  (`fallbacks: "default"`).

## Apontamento de horas

Cada pessoa aponta as próprias horas nas tarefas dos projetos de que participa. A duração vai em
`minutos` (90 = 1h30). Não se apontam horas em datas futuras, e a soma de um dia, considerando todas as
tarefas, não passa do limite diário (12h por padrão). Só quem apontou pode editar ou excluir.

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/tarefas/{id}/apontamentos` | membro | Horas da tarefa e o total |
| `POST` | `/api/tarefas/{id}/apontamentos` | membro | Aponta horas (`data`, `minutos`, `descricao`) |
| `PUT` / `DELETE` | `/api/apontamentos/{id}` | autor | Edita ou exclui o apontamento |
| `GET` | `/api/apontamentos/meus?inicio=&fim=` | autenticado | Suas horas no período, com o total de cada dia. Sem datas: semana atual |
| `GET` | `/api/apontamentos/consolidado?inicio=&fim=&projetoId=` | gestor | Horas por pessoa e por projeto nos projetos que você gere (ADMIN: todos) |
| `GET` | `/api/apontamentos/relatorio.csv?inicio=&fim=&projetoId=` | gestor | Mesmo escopo do consolidado, um apontamento por linha, em CSV |

Os períodos têm no máximo 366 dias. Excluir uma tarefa exclui também as horas apontadas nela.
O CSV usa `;` como separador, vírgula decimal e BOM UTF-8, para abrir direto no Excel em português.

## Dashboard

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| `GET` | `/api/dashboard?inicio=&fim=&projetoId=` | autenticado | Indicadores dos projetos de que você participa (ADMIN: todos) |

A resposta traz um resumo (projetos, tarefas, concluídas, atrasadas e horas no período), tarefas por
status, horas por projeto, horas por dia e as 10 tarefas mais atrasadas. Sem datas, o período é dos
últimos 30 dias. O período vale para as horas; tarefas e atrasos mostram a situação atual.

- **Status** é o nome da coluna do kanban; colunas com o mesmo nome em quadros diferentes são somadas.
- **Concluída** é a tarefa que está na última coluna do seu quadro.
- **Atrasada** é a tarefa com prazo anterior a hoje que ainda não está na última coluna.

## Erros

Todos os erros seguem o formato Problem Details (RFC 9457), com `status` e `detail`:

| Status | Quando |
|---|---|
| 400 | Dados inválidos (com `erros` por campo), JSON malformado ou parâmetro inválido |
| 401 | Sem token, token inválido ou credenciais erradas |
| 403 | Sem permissão para a operação |
| 404 | Recurso inexistente ou que o usuário não pode ver |
| 409 | Conflito (e-mail já cadastrado, membro repetido) |
| 422 | Regra de negócio violada (ex.: remover o único gestor, excluir coluna com tarefas, passar do limite diário de horas) |

## Testes

```bash
./mvnw test
```

Os testes de integração usam Testcontainers e são ignorados quando o Docker não está disponível.
