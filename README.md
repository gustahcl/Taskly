# Taskly

[![CI](https://github.com/gustahcl/Taskly/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/gustahcl/Taskly/actions/workflows/ci.yml)

Plataforma de gestão de projetos e tarefas com quadro kanban e apontamento de horas.

> **Status:** MVP em desenvolvimento. Já funcionam cadastro e login com JWT, perfis de acesso,
> projetos com equipe e papéis, quadros kanban com tarefas, comentários e drag-and-drop, apontamento
> de horas com visão semanal e consolidado para o gestor, e dashboard com gráficos e exportação em CSV.

## Stack

| Camada | Tecnologias |
|---|---|
| Back-end | Java 17, Spring Boot, Spring Security (JWT), Spring Data JPA, Flyway |
| Front-end | Angular, Angular Material, Angular CDK, Chart.js |
| Banco | PostgreSQL 16 |
| Infra | Docker, Docker Compose, GitHub Actions |
| Testes | JUnit, Mockito, Testcontainers |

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
- **Apontamento de horas:** cada pessoa registra as horas trabalhadas por tarefa (ex.: `1h30`, `45m`),
  numa tela semanal com o total de cada dia ou direto no detalhe da tarefa. Limite diário configurável
  (12h por padrão), sem datas futuras, e só o autor edita. O gestor vê o consolidado por pessoa e por
  projeto em qualquer período.
- **Dashboard:** tarefas por status, taxa de conclusão, tarefas atrasadas, horas por projeto e por dia,
  com filtro de período e de projeto. Gestores exportam o relatório de horas em CSV (abre direto no Excel).

A lista completa de rotas da API está no [README do back-end](backend/README.md).

## Roadmap

- [x] Autenticação com JWT e perfis (ADMIN, GERENTE, MEMBRO) no back-end
- [x] Telas de login, cadastro e layout no Angular
- [x] Projetos e membros
- [x] Quadros e tarefas com kanban (drag-and-drop)
- [x] Apontamento de horas
- [x] Dashboard
- [ ] Testes, CI e deploy
- [ ] Tempo real (WebSocket) e histórico de alterações

## Convenções

- Branches: `main` (estável), `develop` (integração) e `feature/*`
- Commits no padrão [Conventional Commits](https://www.conventionalcommits.org/pt-br/)
