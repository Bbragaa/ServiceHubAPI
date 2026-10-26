# ServiceHub API

API REST da plataforma **ServiceHub**, que conecta **prestadores de serviço** (eletricistas, diaristas, professores
particulares, técnicos de informática...) a **clientes**.

O projeto implementa:

- **Usuários** (`/api/v1/users`): administradores (`ADMIN`), prestadores (`PROVIDER`) e clientes (`CLIENT`).
- **Serviços** (`/api/v1/services`): serviços oferecidos por um usuário `PROVIDER` (entidade Java `ServiceOffering`).
- **Autenticação JWT** (`POST /api/auth/login`) com Spring Security e controle de acesso por papel (`@PreAuthorize`).
- **Endpoint alternativo GraphQL** (`POST /graphql`), com queries de prestadores/serviços e a mutation `bookService`,
  que cria agendamentos (tabela `service_requests`).

Avaliações (`reviews`) ficam para a próxima sprint.

## Tecnologias

| Tecnologia | Uso |
|---|---|
| Java 21 + Spring Boot 3.5 | Base da aplicação |
| Spring Web | Controllers REST |
| Spring Data JPA / Hibernate | Persistência e query methods derivados |
| Bean Validation | Validação dos DTOs (`@NotBlank`, `@Email`, `@Size`, `@DecimalMin`...) |
| PostgreSQL 15 (Docker) | Banco de dados |
| Flyway | Versionamento do schema (migrations V1..V5) |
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
├── controller   → REST (@Valid + @PreAuthorize), AuthController (login) e resolvers GraphQL
├── service      → regras de negócio (@Service + @Transactional)
├── repository   → interfaces JpaRepository com query methods derivados
├── model        → entidades JPA (User, ServiceOffering, Booking) e enums
├── dto          → records de request/response (a entidade e a senha nunca são expostas)
├── exception    → exceções de domínio + GlobalExceptionHandler (@RestControllerAdvice)
├── security     → JwtService (gera/valida tokens) e JwtAuthFilter (lê o header Authorization)
├── util         → TextSanitizer (escapa HTML em campos de texto livre)
└── config       → SecurityConfig (SecurityFilterChain, BCrypt) e OpenApiConfig (Swagger)
```

### Regras de negócio

- E-mail único (normalizado para minúsculas) → **409 Conflict** se já existir.
- Senha armazenada somente como hash **BCrypt**; nunca é devolvida nas respostas.
- Só usuários `PROVIDER` ativos podem ter serviços → **422 Unprocessable Entity**.
- Preço do serviço deve ser maior que zero → **400** (validação) / **422** (regra no service).
- Um prestador com serviços cadastrados não pode virar `CLIENT` → **422**.
- Ao excluir um prestador, os serviços dele são removidos (`ON DELETE CASCADE`).
- Ninguém se cadastra como `ADMIN` pela rota pública → **422**.
- Só um `CLIENT` ativo contrata serviço ativo; o agendamento guarda o preço do momento (`total_price`).
- Título, descrição, nome e bio passam por `TextSanitizer`: `<script>` vira `&lt;script&gt;` (acentos preservados).

## Segurança e papéis

1. Faça login em `POST /api/auth/login` com e-mail e senha; a resposta traz `token` (válido por 24 h).
2. Envie `Authorization: Bearer <token>` nas demais rotas. Sem token ou com token inválido/expirado → **401**.
3. Perfil sem permissão para a operação → **403**.

Rotas públicas: `POST /api/auth/login`, `POST /api/v1/users` (cadastro), Swagger e GraphiQL.

| Operação | ADMIN | PROVIDER | CLIENT |
|---|---|---|---|
| Listar e excluir usuários | ✔ | ✘ | ✘ |
| Ver usuário / serviços de um prestador | ✔ | ✔ | ✔ |
| Alterar usuário (PUT/PATCH) | qualquer um | só a si mesmo, sem virar ADMIN | só a si mesmo, sem virar ADMIN |
| Consultar serviços | ✔ | ✔ | ✔ |
| Criar serviço | ✔ | só com o próprio `providerId` | ✘ |
| Alterar/excluir serviço | ✔ | só os próprios | ✘ |
| `bookService` (GraphQL) | em nome de qualquer cliente | ✘ | só em nome próprio |

No Swagger, clique em **Authorize** e cole o token.

## GraphQL (endpoint alternativo)

`POST /graphql` usa o mesmo JWT e as mesmas regras do REST. Playground: http://localhost:8080/graphiql (informe o
header `Authorization` na aba *Headers*). Schema em `src/main/resources/graphql/schema.graphqls`.

```graphql
# Prestadores com seus serviços: 1 requisição (no REST seriam 1 + 2 por prestador)
{ providers { fullName services { title price } } }

# Cliente (id 5) contrata o serviço 1
mutation { bookService(serviceId: 1, clientId: 5) { id status totalPrice service { title } } }
```

## Como rodar

Pré-requisitos: **JDK 21** e **Docker**.

```bash
# 1. Subir o PostgreSQL
docker compose up -d

# 2. Subir a aplicação (Flyway cria as tabelas e insere os dados de exemplo)
./mvnw spring-boot:run        # Linux/macOS/Git Bash
mvnw.cmd spring-boot:run      # Windows (cmd/PowerShell)
```

Ou abra o projeto no IntelliJ e clique em **Run** na classe `ServicehubApiApplication`.

A API sobe em `http://localhost:8080`.

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI (JSON):** http://localhost:8080/v3/api-docs

### Testes

```bash
./mvnw test
```

Os testes usam o perfil `test` (H2 em memória), então **não precisam do Docker**:

| Classe | Tipo | O que cobre |
|---|---|---|
| `UserServiceTest`, `ServiceOfferingServiceTest`, `BookingServiceTest` | Unitário (Mockito) | Regras de negócio, sucesso e erro |
| `ServiceOfferingControllerTest` | `@WebMvcTest` + MockMvc | Status HTTP, JSON, validação e regras de papel (401/403) |
| `ServiceOfferingFlowTest` | Integração (`@SpringBootTest`) | Cadastro → login → CRUD com Bearer, 401, 403, 422 |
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
| PUT | `/api/v1/users/{id}` | Substitui todos os campos | 200 | 400, 404, 409, 422 |
| PATCH | `/api/v1/users/{id}` | Atualiza só os campos enviados | 200 | 400, 404, 409, 422 |
| DELETE | `/api/v1/users/{id}` | Exclui usuário | 204 | 400, 403, 404 |
| GET | `/api/v1/users/{id}/services` | Serviços ativos do prestador | 200 | 400, 404 |

### Serviços: `/api/v1/services`

| Método | URI | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/v1/services` | Cadastra serviço | 201 + `Location` | 400, 404, 422 |
| GET | `/api/v1/services?category=&minPrice=&maxPrice=&page=&size=&sort=` | Lista paginada com filtros | 200 | 400, 422 |
| GET | `/api/v1/services/{id}` | Busca por id | 200 | 400, 404 |
| PUT | `/api/v1/services/{id}` | Substitui todos os campos | 200 | 400, 404, 422 |
| PATCH | `/api/v1/services/{id}` | Atualiza só os campos enviados | 200 | 400, 404 |
| DELETE | `/api/v1/services/{id}` | Exclui serviço | 204 | 400, 404 |

Rotas autenticadas devolvem **401** sem token válido e **403** quando o papel não tem permissão (veja a tabela de
papéis). Todos os endpoints também podem devolver **500** em caso de erro inesperado.

### Autenticação: `/api/auth`

| Método | URI | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/auth/login` | Valida e-mail/senha e devolve o JWT | 200 | 400, 401 |

### Formato de erro

Todos os erros seguem o mesmo corpo:

```json
{
  "timestamp": "2026-09-22T19:28:25.085982",
  "status": 400,
  "error": "Bad Request",
  "message": "Um ou mais campos são inválidos",
  "path": "/api/v1/users",
  "details": [
    "email: deve ser um endereço de e-mail bem formado",
    "fullName: não deve estar em branco",
    "password: tamanho deve ser entre 8 e 72"
  ]
}
```

## Exemplos com curl

> No Windows PowerShell use `curl.exe` (o `curl` do PowerShell 5 é um alias de `Invoke-WebRequest`) ou rode os
> comandos no Git Bash.

```bash
# Login como ADMIN (pode tudo) e como PROVIDER (Carlos, id 1), guardando os tokens
login() { curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d "{\"email\":\"$1\",\"password\":\"senha123\"}" | sed 's/.*"token":"\([^"]*\)".*/\1/'; }
TOKEN=$(login admin@servicehub.com)
PROVIDER_TOKEN=$(login carlos.eletricista@servicehub.com)
```

### Usuários

```bash
# Criar (201 + header Location)
curl -i -X POST http://localhost:8080/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Paulo Henrique Rocha","email":"paulo.encanador@servicehub.com","password":"SenhaForte@123","phone":"(11) 95555-1234","bio":"Encanador residencial","role":"PROVIDER"}'

# Listar com paginação e filtros
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/v1/users?page=0&size=5&sort=fullName,asc"
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/v1/users?role=PROVIDER"
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/v1/users?name=silva"

# Buscar por id
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/users/1

# Serviços de um prestador
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/users/1/services

# PUT: substitui todos os campos
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8080/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Carlos Eduardo Souza","email":"carlos.souza@servicehub.com","password":"NovaSenha@123","phone":"(11) 98765-4321","bio":"Eletricista NR-10","role":"PROVIDER"}'

# PATCH: altera só a bio
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8080/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"bio":"Eletricista com 12 anos de experiência, atendo também em fins de semana."}'

# DELETE (204)
curl -H "Authorization: Bearer $TOKEN" -i -X DELETE http://localhost:8080/api/v1/users/7
```

### Serviços

```bash
# Criar (201 + header Location)
curl -H "Authorization: Bearer $TOKEN" -i -X POST http://localhost:8080/api/v1/services \
  -H "Content-Type: application/json" \
  -d '{"title":"Instalação de ventilador de teto","description":"Instalação com suporte e ligação elétrica","price":120.00,"category":"ELECTRICAL","providerId":1}'

# Listar com filtros
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/v1/services?category=TUTORING"
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/v1/services?minPrice=50&maxPrice=150&sort=price,desc"

# Buscar por id
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/services/1

# PUT: substitui todos os campos
curl -H "Authorization: Bearer $TOKEN" -X PUT http://localhost:8080/api/v1/services/1 \
  -H "Content-Type: application/json" \
  -d '{"title":"Instalação elétrica residencial completa","description":"Inclui quadro de distribuição","price":180.00,"category":"ELECTRICAL","providerId":1}'

# PATCH: reajusta só o preço
curl -H "Authorization: Bearer $TOKEN" -X PATCH http://localhost:8080/api/v1/services/1 \
  -H "Content-Type: application/json" \
  -d '{"price":199.90}'

# DELETE (204)
curl -H "Authorization: Bearer $TOKEN" -i -X DELETE http://localhost:8080/api/v1/services/8
```

### Cenários de erro

```bash
# 404: id inexistente
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/users/9999

# 400: id em formato inválido
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/services/abc

# 400: campos inválidos
curl -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"","email":"nao-e-email","password":"123","role":"CLIENT"}'

# 409: e-mail já cadastrado
curl -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"Outro João","email":"joao.pedro@email.com","password":"SenhaForte@123","role":"CLIENT"}'

# 401: sem token
curl -i http://localhost:8080/api/v1/services

# 403: PROVIDER (Carlos, id 1) tentando cadastrar serviço em nome de outro prestador
curl -H "Authorization: Bearer $PROVIDER_TOKEN" -X POST http://localhost:8080/api/v1/services -H "Content-Type: application/json" \
  -d '{"title":"Faxina","price":100.00,"category":"CLEANING","providerId":2}'
```
