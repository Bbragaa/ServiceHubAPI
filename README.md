# ServiceHub API

API REST da plataforma **ServiceHub**, que conecta **prestadores de serviço** (eletricistas, diaristas, professores
particulares, técnicos de informática...) a **clientes**.

O projeto implementa:

- **Usuários** (`/api/v1/users`): administradores (`ADMIN`), prestadores (`PROVIDER`) e clientes (`CLIENT`).
- **Serviços** (`/api/v1/services`): serviços oferecidos por um usuário `PROVIDER` (entidade Java `ServiceOffering`).
- **Autenticação JWT** (`/api/v1/auth/register` e `/api/v1/auth/login`) com Spring Security e controle de acesso
  por papel (`@PreAuthorize`).
- **Ordens de serviço** (`/api/v1/service-requests`): contratação e ciclo PENDING → ACCEPTED → IN_PROGRESS → COMPLETED.
- **Avaliações** (`/api/v1/service-requests/{id}/reviews`): nota de 1 a 5 depois da conclusão.
- **Erros em ProblemDetail** (RFC 9457, `application/problem+json`) e **CORS** liberado para a bancada de testes.
- **Endpoint alternativo GraphQL** (`POST /graphql`), com queries de prestadores/serviços e a mutation `bookService`.

## Tecnologias

| Tecnologia | Uso |
|---|---|
| Java 21 + Spring Boot 3.5 | Base da aplicação |
| Spring Web | Controllers REST |
| Spring Data JPA / Hibernate | Persistência e query methods derivados |
| Bean Validation | Validação dos DTOs (`@NotBlank`, `@Email`, `@Size`, `@DecimalMin`...) |
| PostgreSQL 15 (Docker) | Banco de dados |
| Flyway | Versionamento do schema (migrations V1..V8) |
| springdoc-openapi 2.8 | Documentação OpenAPI 3 + Swagger UI |
| Spring Security | `SecurityFilterChain` stateless, BCrypt e `@PreAuthorize` |
| jjwt 0.12 | Geração e validação dos tokens JWT (HS256) |
| Spring for GraphQL | Endpoint alternativo `/graphql` + GraphiQL |
| Apache Commons Text | Sanitização de campos de texto livre |
| Lombok | Getters/setters das entidades |
| JUnit 5 + Mockito + MockMvc + H2 | Testes unitários, de controller e de integração |

## Arquitetura

```
com.servicehub
├── controller   → REST (@Valid + @PreAuthorize), AuthController (cadastro/login) e resolvers GraphQL
├── service      → regras de negócio (@Service + @Transactional)
├── repository   → interfaces JpaRepository com query methods derivados
├── model        → entidades JPA (User, ServiceOffering, Booking, Review) e enums
├── dto          → records de request/response (a entidade e a senha nunca são expostas)
├── exception    → exceções de domínio + GlobalExceptionHandler (@RestControllerAdvice → ProblemDetail)
├── security     → JwtService, JwtAuthFilter e ProblemResponseWriter (401/403 em ProblemDetail)
├── util         → TextSanitizer (escapa HTML em campos de texto livre)
└── config       → SecurityConfig (SecurityFilterChain, BCrypt, CORS) e OpenApiConfig (Swagger)
```

### Regras de negócio

- E-mail único (normalizado para minúsculas) → **409 Conflict** se já existir.
- Senha armazenada somente como hash **BCrypt**; nunca é devolvida nas respostas.
- O prestador de um serviço é sempre o usuário do token (não existe `providerId` no corpo) → RN04.
- Preço do serviço deve ser maior que zero → **400** (validação) / **409** (regra no service).
- Um prestador com serviços cadastrados não pode virar `CLIENT` → **409**.
- Ao excluir um prestador, os serviços dele são removidos (`ON DELETE CASCADE`).
- Ninguém se cadastra como `ADMIN` pela rota pública → **409**.
- `CLIENT` e `PROVIDER` contratam serviços ativos; ninguém contrata o próprio serviço; `ADMIN` não abre ordens → RN06.
- A ordem guarda o preço do momento (`totalPrice`) → RN07.
- Mudanças de status seguem a máquina de estados; transição inválida → **409** `invalid-transition` → RN08.
- Só quem contratou avalia, só depois de `COMPLETED`, uma única vez → RN09.
- Título, descrição, nome e bio passam por `TextSanitizer`: `<script>` vira `&lt;script&gt;` (acentos preservados).

## Segurança e papéis

1. Cadastre-se em `POST /api/v1/auth/register` (papel `CLIENT` ou `PROVIDER`).
2. Faça login em `POST /api/v1/auth/login`; a resposta traz `accessToken` (válido por 24 h).
3. Envie `Authorization: Bearer <accessToken>` nas demais rotas. Sem token ou com token inválido/expirado → **401**.
4. Perfil sem permissão para a operação → **403**.

Rotas públicas: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/info`, `GET /api/v1/services`,
`GET /api/v1/services/{id}`, `GET /api/v1/services/{id}/reviews`, `GET /api/v1/reviews/{id}`, Swagger e GraphiQL.

CORS: as origens liberadas vêm de `CORS_ALLOWED_ORIGINS` (padrão `http://localhost:5173`, a bancada de testes).

| Operação | ADMIN | PROVIDER | CLIENT |
|---|---|---|---|
| Listar e excluir usuários | ✔ | ✘ | ✘ |
| Ver usuário / serviços de um prestador | ✔ | ✔ | ✔ |
| Alterar usuário (PUT/PATCH) | qualquer um | só a si mesmo, sem virar ADMIN | só a si mesmo, sem virar ADMIN |
| Consultar serviços | ✔ | ✔ | ✔ |
| Criar serviço | ✘ | ✔ (o prestador é ele mesmo) | ✘ |
| Alterar/excluir serviço | ✔ | só os próprios | ✘ |
| Contratar serviço (abrir ordem) | ✘ | ✔ (menos o próprio serviço) | ✔ |
| Aceitar / iniciar / concluir ordem | ✔ | só ordens dos próprios serviços | ✘ |
| Cancelar ordem (PENDING ou ACCEPTED) | ✔ | ordens que recebeu ou abriu | ordens que abriu |
| Avaliar ordem COMPLETED | ✘ | ordens que abriu | ordens que abriu |
| `bookService` (GraphQL) | em nome de qualquer usuário | só em nome próprio | só em nome próprio |

No Swagger, clique em **Authorize** e cole o token.

## GraphQL (endpoint alternativo)

`POST /graphql` usa o mesmo JWT e as mesmas regras do REST. Playground: http://localhost:8090/graphiql (informe o
header `Authorization` na aba *Headers*). Schema em `src/main/resources/graphql/schema.graphqls`.

```graphql
# Prestadores com seus serviços: 1 requisição (no REST seriam 1 + 2 por prestador)
{ providers { fullName services { title price } } }

# Cliente (id 5) contrata o serviço 1
mutation { bookService(serviceId: 1, clientId: 5) { id status totalPrice service { title } } }
```

## Como rodar

Pré-requisito: **Docker**. Não precisa de Java nem Maven: o `Dockerfile` compila o projeto.

```bash
docker compose up -d --build
```

Sobe o PostgreSQL e a API, sem passo manual. A API fica em **http://localhost:8090** (o Flyway cria as tabelas e os
dados de exemplo). Confira em http://localhost:8090/api/v1/info.

- **Swagger UI:** http://localhost:8090/swagger-ui.html
- **OpenAPI (JSON):** http://localhost:8090/v3/api-docs

Variáveis de ambiente (todas com valor padrão; para trocar, copie `.env.example` para `.env`):

| Variável | Padrão | Uso |
|---|---|---|
| `API_PORT` | `8090` | Porta da API no host |
| `DB_PORT` | `5433` | Porta do PostgreSQL no host |
| `DB_USER` / `DB_PASSWORD` | `servicehub` / `secret` | Credenciais do banco |
| `JWT_SECRET` | segredo de desenvolvimento | Chave HS256 em Base64 (32 bytes ou mais) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Origens liberadas no CORS, separadas por vírgula |

Para rodar pela IDE (JDK 21): suba só o banco com `docker compose up -d db` e rode `ServicehubApiApplication`
(ou `mvnw.cmd spring-boot:run`). Nesse caso a API fica em `http://localhost:8080`.

### Bancada de testes do professor

Com a API no ar, rode a bancada (`eduwinner/servicehub-api`, pasta `frontend`, comando `node serve.mjs`), abra
http://localhost:5173, informe a URL `http://localhost:8090` e clique em **Executar ciclo completo**. O teste
`ServiceRequestFlowTest` reproduz os mesmos 15 passos.

### Testes

```bash
./mvnw test
```

Os testes usam o perfil `test` (H2 em memória), então **não precisam do Docker**:

| Classe | Tipo | O que cobre |
|---|---|---|
| `UserServiceTest`, `ServiceOfferingServiceTest`, `BookingServiceTest` | Unitário (Mockito) | Regras de negócio e máquina de estados |
| `ServiceOfferingControllerTest` | `@WebMvcTest` + MockMvc | Status HTTP, JSON, validação e regras de papel (401/403) |
| `ServiceOfferingFlowTest` | Integração (`@SpringBootTest`) | Cadastro → login → CRUD com Bearer, 401, 403, 409, CORS |
| `ServiceRequestFlowTest` | Integração | Os 15 passos da bancada, RN09 (avaliação) e RN13 (só as próprias ordens) |
| `GraphQLFlowTest` | Integração | Query `providers`, mutation `bookService` e negação FORBIDDEN |

### Dados de exemplo (V3__Seed_data.sql)

| id | Nome | Role |
|---|---|---|
| 1 | Carlos Eduardo Souza (eletricista) | PROVIDER |
| 2 | Maria Aparecida Santos (diarista) | PROVIDER |
| 3 | Ana Beatriz Lima (professora) | PROVIDER |
| 4 | Rafael Oliveira Costa (informática) | PROVIDER |
| 5 | João Pedro Almeida | CLIENT |
| 6 | Fernanda Rodrigues | CLIENT |
| 7 | Lucas Martins Ferreira | CLIENT |
| 8 | Administrador ServiceHub (`admin@servicehub.com`, criado no V4) | ADMIN |

Também são criados 8 serviços (ids 1 a 8). A senha de todos os usuários de exemplo é `senha123`.

## Endpoints

### Usuários: `/api/v1/users`

| Método | URI | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/v1/users` | Cadastra usuário | 201 + `Location` | 400, 409 |
| GET | `/api/v1/users?name=&role=&page=&size=&sort=` | Lista paginada com filtros | 200 | 400 |
| GET | `/api/v1/users/{id}` | Busca por id | 200 | 400, 404 |
| PUT | `/api/v1/users/{id}` | Substitui todos os campos | 200 | 400, 404, 409 |
| PATCH | `/api/v1/users/{id}` | Atualiza só os campos enviados | 200 | 400, 404, 409 |
| DELETE | `/api/v1/users/{id}` | Exclui usuário | 204 | 400, 403, 404 |
| GET | `/api/v1/users/{id}/services` | Serviços ativos do prestador | 200 | 400, 404 |

### Serviços: `/api/v1/services`

| Método | URI | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/v1/services` | Cadastra serviço do prestador logado | 201 + `Location` | 400, 401, 403, 409 |
| GET | `/api/v1/services?category=&minPrice=&maxPrice=&page=&size=&sort=` | Lista paginada (pública) | 200 | 400, 409 |
| GET | `/api/v1/services/{id}` | Busca por id (pública) | 200 | 400, 404 |
| GET | `/api/v1/services/{id}/reviews` | Avaliações do serviço (pública, paginada) | 200 | 404 |
| PUT | `/api/v1/services/{id}` | Substitui todos os campos | 200 | 400, 404, 409 |
| PATCH | `/api/v1/services/{id}` | Atualiza só os campos enviados | 200 | 400, 404 |
| DELETE | `/api/v1/services/{id}` | Exclui serviço | 204 | 400, 404 |

Rotas autenticadas devolvem **401** sem token válido e **403** quando o papel não tem permissão (veja a tabela de
papéis). Todos os endpoints também podem devolver **500** em caso de erro inesperado.

### Ordens de serviço: `/api/v1/service-requests`

| Método | URI | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/v1/service-requests` | Contrata um serviço (ordem PENDING) | 201 + `Location` | 400, 401, 403, 404, 409 |
| GET | `/api/v1/service-requests?status=&role=client\|provider` | Minhas ordens (ADMIN vê todas) | 200 | 400, 401 |
| GET | `/api/v1/service-requests/{id}` | Busca ordem em que participo | 200 | 401, 403, 404 |
| PATCH | `/api/v1/service-requests/{id}/status` | Muda o status (`{"status": "ACCEPTED"}`) | 200 | 400, 401, 403, 404, 409 |
| POST | `/api/v1/service-requests/{id}/reviews` | Avalia a ordem concluída | 201 + `Location` | 400, 401, 403, 404, 409 |

Máquina de estados: `PENDING → ACCEPTED → IN_PROGRESS → COMPLETED` (prestador dono) e `PENDING/ACCEPTED → CANCELLED`
(quem abriu a ordem ou o prestador). Qualquer outra combinação → **409**.

### Autenticação e status: `/api/v1/auth`, `/api/v1/info`

| Método | URI | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/v1/auth/register` | Cadastro público (CLIENT ou PROVIDER) | 201 + `Location` | 400, 409 |
| POST | `/api/v1/auth/login` | Valida e-mail/senha e devolve `accessToken` | 200 | 400, 401 |
| GET | `/api/v1/info` | `{status, version, message}` | 200 | — |
| GET | `/api/v1/reviews/{id}` | Avaliação por id (pública) | 200 | 404 |

### Formato de erro

Todos os erros são `application/problem+json` no formato **ProblemDetail** (RFC 9457). O `type` usa o prefixo
`urn:servicehub:problem:` (`validation-error`, `unauthorized`, `forbidden`, `not-found`, `email-already-exists`,
`business-rule`, `invalid-transition`, `internal-error`):

```json
{
  "type": "urn:servicehub:problem:invalid-transition",
  "title": "Transição de status inválida",
  "status": 409,
  "detail": "Não é possível mudar de COMPLETED para PENDING.",
  "instance": "/api/v1/service-requests/31/status",
  "timestamp": "2026-11-10T15:15:40Z"
}
```

Erros de validação (400) trazem também `errors: [{"field": "price", "message": "deve ser maior que zero"}]`.

## Exemplos com curl

> No Windows PowerShell use `curl.exe` (o `curl` do PowerShell 5 é um alias de `Invoke-WebRequest`) ou rode os
> comandos no Git Bash.

```bash
# Login como ADMIN (pode tudo) e como PROVIDER (Carlos, id 1), guardando os tokens
login() { curl -s -X POST http://localhost:8090/api/v1/auth/login -H "Content-Type: application/json" \
  -d "{\"email\":\"$1\",\"password\":\"senha123\"}" | sed 's/.*"accessToken":"\([^"]*\)".*/\1/'; }
TOKEN=$(login admin@servicehub.com)
PROVIDER_TOKEN=$(login carlos.eletricista@servicehub.com)
```

### Usuários

```bash
# Criar (201 + header Location)
curl -i -X POST http://localhost:8090/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Paulo Henrique Rocha","email":"paulo.encanador@servicehub.com","password":"SenhaForte@123","phone":"(11) 95555-1234","bio":"Encanador residencial","role":"PROVIDER"}'

# Listar com paginação e filtros
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8090/api/v1/users?page=0&size=5&sort=fullName,asc"
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8090/api/v1/users?role=PROVIDER"
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8090/api/v1/users?name=silva"

# Buscar por id
curl -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/users/1

# Serviços de um prestador
curl -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/users/1/services

# PUT: substitui todos os campos
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8090/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Carlos Eduardo Souza","email":"carlos.souza@servicehub.com","password":"NovaSenha@123","phone":"(11) 98765-4321","bio":"Eletricista NR-10","role":"PROVIDER"}'

# PATCH: altera só a bio
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8090/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"bio":"Eletricista com 12 anos de experiência, atendo também em fins de semana."}'

# DELETE (204)
curl -H "Authorization: Bearer $TOKEN" -i -X DELETE http://localhost:8090/api/v1/users/7
```

### Serviços

```bash
# Criar (201 + header Location). O prestador é o dono do token
curl -H "Authorization: Bearer $PROVIDER_TOKEN" -i -X POST http://localhost:8090/api/v1/services \
  -H "Content-Type: application/json" \
  -d '{"title":"Instalação de ventilador de teto","description":"Instalação com suporte e ligação elétrica","price":120.00,"category":"ELETRICA"}'

# Listar com filtros
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8090/api/v1/services?category=LIMPEZA"
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8090/api/v1/services?minPrice=50&maxPrice=150&sort=price,desc"

# Buscar por id
curl -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/services/1

# PUT: substitui todos os campos
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8090/api/v1/services/1 \
  -H "Content-Type: application/json" \
  -d '{"title":"Instalação elétrica residencial completa","description":"Inclui quadro de distribuição","price":180.00,"category":"ELETRICA"}'

# PATCH: reajusta só o preço
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8090/api/v1/services/1 \
  -H "Content-Type: application/json" \
  -d '{"price":199.90}'

# DELETE (204)
curl -H "Authorization: Bearer $TOKEN" -i -X DELETE http://localhost:8090/api/v1/services/8
```

### Cenários de erro

```bash
# 404: id inexistente
curl -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/users/9999

# 400: id em formato inválido
curl -H "Authorization: Bearer $TOKEN" http://localhost:8090/api/v1/services/abc

# 400: campos inválidos
curl -X POST http://localhost:8090/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"","email":"nao-e-email","password":"123","role":"CLIENT"}'

# 409: e-mail já cadastrado
curl -X POST http://localhost:8090/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"Outro João","email":"joao.pedro@email.com","password":"SenhaForte@123","role":"CLIENT"}'

# 401: sem token
curl -i -X POST http://localhost:8090/api/v1/services -H "Content-Type: application/json" \
  -d '{"title":"Faxina","price":100.00,"category":"LIMPEZA"}'

# 403: CLIENT (João, id 5) tentando cadastrar serviço
CLIENT_TOKEN=$(login joao.pedro@email.com)
curl -i -H "Authorization: Bearer $CLIENT_TOKEN" -X POST http://localhost:8090/api/v1/services -H "Content-Type: application/json" \
  -d '{"title":"Faxina","price":100.00,"category":"LIMPEZA"}'
```
