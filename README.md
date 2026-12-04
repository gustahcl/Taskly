# Taskly

[![CI](https://github.com/gustahcl/Taskly/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/gustahcl/Taskly/actions/workflows/ci.yml)

Plataforma de gestão de projetos e tarefas com quadro kanban e apontamento de horas.

> **Status:** MVP em desenvolvimento. Já funcionam cadastro e login com JWT, perfis de acesso,
> projetos com equipe e papéis, quadros kanban com tarefas, comentários e drag-and-drop, apontamento
> de horas com visão semanal e consolidado para o gestor, e dashboard com gráficos e exportação em CSV.

## O problema

Equipes pequenas e consultorias costumam espalhar o trabalho entre um quadro de tarefas, uma planilha
de horas e relatórios montados à mão no fim do mês. O Taskly junta as três coisas: as tarefas vivem
num kanban por projeto, as horas são apontadas na própria tarefa, e o gestor enxerga andamento, atrasos
e horas por pessoa e por projeto num só lugar, com exportação para o Excel.

## Arquitetura

```mermaid
flowchart LR
    U([Navegador]) -->|HTTPS| W

    subgraph web [Front-end · container Nginx]
        W[Angular SPA<br/>Material + Chart.js]
    end

    subgraph api [API · container Spring Boot]
        direction TB
        S[Spring Security<br/>JWT stateless] --> C[Controllers REST<br/>+ OpenAPI]
        C --> SV[Serviços<br/>regras de acesso e negócio]
        SV --> R[Spring Data JPA]
        SV -.->|evento após o commit| B[Broker STOMP<br/>/topic/quadros/id]
    end

    W -->|/api/*| S
    B -.->|WebSocket /api/ws| W
    R --> DB[(PostgreSQL 16<br/>migrations Flyway)]
```

- O front chama sempre `/api`: em desenvolvimento o `ng serve` faz o proxy, e em produção o Nginx.
- A API é stateless: access token JWT de 15 minutos e refresh token de uso único guardado como hash.
- Cada módulo do back-end (`auth`, `projeto`, `quadro`, `tarefa`, `apontamento`, `dashboard`) tem
  controller, serviço e repositório próprios; as regras de quem vê e altera o quê ficam nos serviços.
- O schema é versionado pelo Flyway; o Hibernate só valida o mapeamento.
- Tempo real com STOMP sobre WebSocket: quando uma tarefa ou coluna muda, a API publica um aviso no canal
  do quadro depois do commit, e quem está com o quadro aberto recarrega. O token vai no frame `CONNECT` e
  cada assinatura é liberada só para membros do projeto.

## Stack

| Camada | Tecnologias |
|---|---|
| Back-end | Java 17, Spring Boot, Spring Security (JWT), Spring Data JPA, Flyway, WebSocket (STOMP) |
| Front-end | Angular, Angular Material, Angular CDK, Chart.js, STOMP.js |
| Banco | PostgreSQL 16 |
| Infra | Docker, Docker Compose, GitHub Actions |
| Testes | JUnit, Mockito, Testcontainers, JaCoCo, Vitest |
| Documentação | OpenAPI 3 (springdoc + Swagger UI) |

## Estrutura

```
Taskly/
├── backend/            # API REST (Spring Boot)
├── frontend/           # Aplicação web (Angular)
├── .github/workflows/  # CI no GitHub Actions
├── docker-compose.yml  # PostgreSQL (dev) e a aplicação completa (perfil app)
└── .env.example        # Variáveis de ambiente
```

## Como rodar

### Tudo com Docker

Só precisa do Docker:

```bash
cp .env.example .env        # troque a senha do banco e o JWT_SECRET
docker compose --profile app up -d --build
```

A aplicação fica em http://localhost:8081 (porta configurável em `WEB_PORT`). O Nginx serve o front e
repassa `/api` para a API, então tudo responde no mesmo endereço.

### Desenvolvimento

Pré-requisitos: Java 17, Docker e Node.js 22.12+ ou 24+.

```bash
# 1. Banco de dados
cp .env.example .env        # troque a senha
docker compose up -d

# 2. API (http://localhost:8080)
cd backend
./mvnw spring-boot:run

# 3. Front-end (http://localhost:4200), em outro terminal
cd frontend
npm install
npm start
```

Para ter um ADMIN logo na primeira subida, defina `TASKLY_ADMIN_EMAIL` e `TASKLY_ADMIN_SENHA`
antes de iniciar a API. Os demais usuários se cadastram pela tela e entram como Membro.

A documentação interativa da API (Swagger UI) fica em http://localhost:8080/swagger-ui.html; o
contrato OpenAPI, em `/v3/api-docs`. Para chamar rotas protegidas, faça login em `/api/auth/login` e
cole o `accessToken` no botão **Authorize**.

Testes:

```bash
cd backend && ./mvnw verify                   # usa Testcontainers (Docker ligado); cobertura em target/site/jacoco
cd frontend && npm test -- --watch=false      # Vitest
```

A cada push e pull request em `main` e `develop`, o GitHub Actions roda o build e os testes do back-end
e do front-end ([workflow](.github/workflows/ci.yml)).

## Funcionalidades

- **Perfis de acesso:** ADMIN gerencia usuários e vê todos os projetos; GERENTE cria projetos;
  MEMBRO participa dos projetos para os quais foi convidado.
- **Projetos:** cliente, datas, status e equipe. Cada membro é gestor ou colaborador do projeto.
- **Kanban:** quadros com colunas configuráveis, tarefas com responsável, prioridade e prazo,
  comentários, drag-and-drop entre colunas e filtros.
- **Tempo real:** o quadro se atualiza sozinho quando outra pessoa cria, edita, move ou comenta uma
  tarefa. Se a conexão cair, o front tenta de novo com espera crescente e recarrega o quadro ao voltar.
- **Apontamento de horas:** cada pessoa registra as horas trabalhadas por tarefa (ex.: `1h30`, `45m`),
  numa tela semanal com o total de cada dia ou direto no detalhe da tarefa. Limite diário configurável
  (12h por padrão), sem datas futuras, e só o autor edita. O gestor vê o consolidado por pessoa e por
  projeto em qualquer período.
- **Dashboard:** tarefas por status, taxa de conclusão, tarefas atrasadas, horas por projeto e por dia,
  com filtro de período e de projeto. Gestores exportam o relatório de horas em CSV (abre direto no Excel).
- **Histórico de alterações:** cada mudança fica registrada com quem fez, quando e o valor antes e depois
  de cada campo (título, responsável, prioridade, prazo, coluna, papel na equipe...). O detalhe da tarefa
  mostra a linha do tempo dela, e a página do projeto mostra a atividade recente, inclusive de tarefas e
  quadros que já foram excluídos.
- **Resumo semanal com IA:** na página do projeto, o botão "Gerar resumo" monta um texto curto com o que
  foi concluído nos últimos 7 dias, as tarefas atrasadas e as horas por pessoa, pronto para copiar e mandar
  ao cliente ou ao gestor. Opcional: precisa de `ANTHROPIC_API_KEY` no `.env`.

A lista completa de rotas da API está no [README do back-end](backend/README.md).

## Roadmap

- [x] Autenticação com JWT e perfis (ADMIN, GERENTE, MEMBRO) no back-end
- [x] Telas de login, cadastro e layout no Angular
- [x] Projetos e membros
- [x] Quadros e tarefas com kanban (drag-and-drop)
- [x] Apontamento de horas
- [x] Dashboard
- [x] Testes, cobertura e CI no GitHub Actions
- [x] Imagens Docker e documentação da API (Swagger)
- [ ] Deploy
- [x] Tempo real (WebSocket)
- [x] Histórico de alterações
- [x] Resumo semanal com IA

## Convenções

- Branches: `main` (estável), `develop` (integração) e `feature/*`
- Commits no padrão [Conventional Commits](https://www.conventionalcommits.org/pt-br/)
