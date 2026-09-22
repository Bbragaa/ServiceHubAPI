# ServiceHub API

API REST da plataforma **ServiceHub**, que conecta **prestadores de serviço** (eletricistas, diaristas, professores
particulares, técnicos de informática...) a **clientes**.

Esta entrega (checkpoint) implementa o CRUD completo de dois recursos:

- **Usuários** (`/api/v1/users`): prestadores (`PROVIDER`) e clientes (`CLIENT`), diferenciados pelo campo `role`.
- **Serviços** (`/api/v1/services`): serviços oferecidos por um usuário `PROVIDER` (entidade Java `ServiceOffering`).

Contratos (`service_requests`) e avaliações (`reviews`) ficam para a próxima sprint.

## Tecnologias

| Tecnologia | Uso |
|---|---|
| Java 21 + Spring Boot 3.5 | Base da aplicação |
| Spring Web | Controllers REST |
| Spring Data JPA / Hibernate | Persistência e query methods derivados |
| Bean Validation | Validação dos DTOs (`@NotBlank`, `@Email`, `@Size`, `@DecimalMin`...) |
| PostgreSQL 15 (Docker) | Banco de dados |
| Flyway | Versionamento do schema (migrations V1..V3) |
| springdoc-openapi 2.8 | Documentação OpenAPI 3 + Swagger UI |
| spring-security-crypto | Hash de senha com BCrypt |
| Lombok | Getters/setters das entidades |
| JUnit 5 + MockMvc | Teste de integração do CRUD de serviços |

## Arquitetura

```
com.servicehub
├── controller   → recebe HTTP, valida com @Valid, delega ao service e monta o ResponseEntity
├── service      → regras de negócio (@Service + @Transactional)
├── repository   → interfaces JpaRepository com query methods derivados
├── model        → entidades JPA (User, ServiceOffering) e enums (UserRole, ServiceCategory)
├── dto          → records de request/response (a entidade e a senha nunca são expostas)
├── exception    → exceções de domínio + GlobalExceptionHandler (@RestControllerAdvice)
└── config       → OpenApiConfig (Swagger) e PasswordEncoderConfig (BCrypt)
```

### Regras de negócio

- E-mail único (normalizado para minúsculas) → **409 Conflict** se já existir.
- Senha armazenada somente como hash **BCrypt**; nunca é devolvida nas respostas.
- Só usuários `PROVIDER` ativos podem ter serviços → **422 Unprocessable Entity**.
- Preço do serviço deve ser maior que zero → **400** (validação) / **422** (regra no service).
- Um prestador com serviços cadastrados não pode virar `CLIENT` → **422**.
- Ao excluir um prestador, os serviços dele são removidos (`ON DELETE CASCADE`).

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

O teste `ServiceOfferingFlowTest` (`@SpringBootTest` + MockMvc) cobre o fluxo do CRUD de serviços (201, 200, 404,
400, 422, 204). **Ele precisa do banco rodando (`docker compose up -d`)**. Cada teste roda dentro de uma transação que
sofre rollback, então os dados do banco não são alterados.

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
| DELETE | `/api/v1/users/{id}` | Exclui usuário | 204 | 400, 404 |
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

Todos os endpoints também podem devolver **500** em caso de erro inesperado.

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

### Usuários

```bash
# Criar (201 + header Location)
curl -i -X POST http://localhost:8080/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Paulo Henrique Rocha","email":"paulo.encanador@servicehub.com","password":"SenhaForte@123","phone":"(11) 95555-1234","bio":"Encanador residencial","role":"PROVIDER"}'

# Listar com paginação e filtros
curl "http://localhost:8080/api/v1/users?page=0&size=5&sort=fullName,asc"
curl "http://localhost:8080/api/v1/users?role=PROVIDER"
curl "http://localhost:8080/api/v1/users?name=silva"

# Buscar por id
curl http://localhost:8080/api/v1/users/1

# Serviços de um prestador
curl http://localhost:8080/api/v1/users/1/services

# PUT: substitui todos os campos
curl -X PUT http://localhost:8080/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Carlos Eduardo Souza","email":"carlos.souza@servicehub.com","password":"NovaSenha@123","phone":"(11) 98765-4321","bio":"Eletricista NR-10","role":"PROVIDER"}'

# PATCH: altera só a bio
curl -X PATCH http://localhost:8080/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"bio":"Eletricista com 12 anos de experiência, atendo também em fins de semana."}'

# DELETE (204)
curl -i -X DELETE http://localhost:8080/api/v1/users/7
```

### Serviços

```bash
# Criar (201 + header Location)
curl -i -X POST http://localhost:8080/api/v1/services \
  -H "Content-Type: application/json" \
  -d '{"title":"Instalação de ventilador de teto","description":"Instalação com suporte e ligação elétrica","price":120.00,"category":"ELECTRICAL","providerId":1}'

# Listar com filtros
curl "http://localhost:8080/api/v1/services?category=TUTORING"
curl "http://localhost:8080/api/v1/services?minPrice=50&maxPrice=150&sort=price,desc"

# Buscar por id
curl http://localhost:8080/api/v1/services/1

# PUT: substitui todos os campos
curl -X PUT http://localhost:8080/api/v1/services/1 \
  -H "Content-Type: application/json" \
  -d '{"title":"Instalação elétrica residencial completa","description":"Inclui quadro de distribuição","price":180.00,"category":"ELECTRICAL","providerId":1}'

# PATCH: reajusta só o preço
curl -X PATCH http://localhost:8080/api/v1/services/1 \
  -H "Content-Type: application/json" \
  -d '{"price":199.90}'

# DELETE (204)
curl -i -X DELETE http://localhost:8080/api/v1/services/8
```

### Cenários de erro

```bash
# 404: id inexistente
curl http://localhost:8080/api/v1/users/9999

# 400: id em formato inválido
curl http://localhost:8080/api/v1/services/abc

# 400: campos inválidos
curl -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"","email":"nao-e-email","password":"123","role":"CLIENT"}'

# 409: e-mail já cadastrado
curl -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"Outro João","email":"joao.pedro@email.com","password":"SenhaForte@123","role":"CLIENT"}'

# 422: cliente (id 5) tentando cadastrar serviço
curl -X POST http://localhost:8080/api/v1/services -H "Content-Type: application/json" \
  -d '{"title":"Faxina","price":100.00,"category":"CLEANING","providerId":5}'
```
