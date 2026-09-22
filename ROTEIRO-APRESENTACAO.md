# Roteiro da apresentação: ServiceHub API (checkpoint)

Duração alvo: **8 a 10 minutos**, 10 slides. O tempo sugerido está entre parênteses.

**Antes de começar:** `docker compose up -d`, aplicação rodando, Swagger aberto em
http://localhost:8080/swagger-ui.html e um terminal com os comandos do slide 7 prontos.

---

## Slide 1: ServiceHub API (0:20)

- Título: **ServiceHub API: plataforma de prestadores de serviço**
- Nome, disciplina (Backend, Engenharia de Software, 6º período), data.

**Fala:** "Vou apresentar a API do ServiceHub, que implementa o CRUD de usuários e de serviços."

---

## Slide 2: Contexto do domínio (1:00)

- Problema: encontrar profissionais de confiança (eletricista, diarista, professor particular...) é difícil.
- O ServiceHub conecta **prestadores (PROVIDER)** a **clientes (CLIENT)**.
- Escopo deste checkpoint:
  - ✅ **Usuários**: prestadores e clientes, diferenciados por `role`
  - ✅ **Serviços**: catálogo de serviços de cada prestador (entidade `ServiceOffering`, para não conflitar com `@Service`)
  - ⏭️ Contratos e avaliações: próxima sprint

---

## Slide 3: Tecnologias e arquitetura em camadas (1:00)

- Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA, Bean Validation
- PostgreSQL 15 no Docker, versionamento com Flyway
- springdoc-openapi (Swagger UI), BCrypt (spring-security-crypto), Lombok

```
Cliente HTTP → Controller → Service → Repository → PostgreSQL
                  │            │
                 DTOs     regras de negócio
                  └──── GlobalExceptionHandler ────┘
```

- **Controller:** só HTTP (valida com `@Valid`, delega, monta o `ResponseEntity`). Zero regra de negócio.
- **Service:** regras de negócio + `@Transactional` (`readOnly = true` nas leituras).
- **Repository:** `JpaRepository` + query methods derivados.
- **DTOs (records):** a entidade e a senha nunca saem da API (OWASP "Excessive Data Exposure").

---

## Slide 4: Modelo de dados e migrations (1:00)

```
users (1) ──────< (N) services
  id, full_name, email UNIQUE,      id, title, description,
  password_hash, phone, bio,        price NUMERIC(10,2), category,
  role CHECK (PROVIDER|CLIENT),     provider_id FK → users ON DELETE CASCADE,
  is_active, created_at, updated_at is_active, created_at, updated_at
```

- `V1__Create_users_table.sql`: tabela users + índice `idx_users_email`
- `V2__Create_services_table.sql`: tabela services + índices `idx_services_provider` e `idx_services_category`
- `V3__Seed_data.sql`: 4 prestadores, 3 clientes e 8 serviços de exemplo
- `ddl-auto=validate`: o **Flyway é dono do schema** e o Hibernate apenas confere se as entidades batem com o banco.

---

## Slide 5: Endpoints e status codes (1:00)

| Recurso | Endpoints |
|---|---|
| Usuários | `POST` · `GET` (paginado, `?name` `?role`) · `GET /{id}` · `PUT` · `PATCH` · `DELETE` · `GET /{id}/services` |
| Serviços | `POST` · `GET` (paginado, `?category` `?minPrice` `?maxPrice`) · `GET /{id}` · `PUT` · `PATCH` · `DELETE` |

- URIs no plural, sem verbos, versionadas em `/api/v1`
- **201** + `Location` (criação) · **200** · **204** (exclusão)
- **400** validação / JSON malformado / tipo errado · **404** não encontrado
- **409** e-mail duplicado · **422** regra de negócio (ex.: CLIENT cadastrando serviço) · **500** inesperado
- Todo erro tem o mesmo formato: `ErrorResponse(timestamp, status, error, message, path, details)`

---

## Slide 6: Swagger UI (1:00)

Mostrar ao vivo em http://localhost:8080/swagger-ui.html:

1. Cabeçalho: título, versão v1.0.0, contato e licença Apache 2.0 (`OpenApiConfig`).
2. Tags **Usuários** e **Serviços** com os 13 endpoints.
3. Abrir `POST /api/v1/users`: summary, descrição, exemplo de payload e respostas 201/400/409/500.
4. Seção **Schemas**: `UserRequest` com descrição e exemplo em cada campo e o `ErrorResponse`.
5. Rodar um "Try it out" no `GET /api/v1/services?category=ELECTRICAL`.

---

## Slide 7: Demonstração ao vivo (2:00)

Executar na ordem (Git Bash ou `curl.exe` no Windows):

```bash
# 1. Listar prestadores (paginação + filtro)
curl "http://localhost:8080/api/v1/users?role=PROVIDER&size=2&sort=fullName,asc"

# 2. Criar prestador → 201 + Location (anotar o id devolvido, ex.: 8)
curl -i -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"Paulo Henrique Rocha","email":"paulo.encanador@servicehub.com","password":"SenhaForte@123","role":"PROVIDER"}'

# 3. Mesmo e-mail de novo → 409
curl -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"Outro","email":"paulo.encanador@servicehub.com","password":"SenhaForte@123","role":"CLIENT"}'

# 4. Payload inválido → 400 com lista de campos
curl -X POST http://localhost:8080/api/v1/users -H "Content-Type: application/json" \
  -d '{"fullName":"","email":"nao-e-email","password":"123","role":"CLIENT"}'

# 5. Criar serviço para o novo prestador → 201 (anotar o id, ex.: 9)
curl -i -X POST http://localhost:8080/api/v1/services -H "Content-Type: application/json" \
  -d '{"title":"Conserto de vazamento","price":130.00,"category":"PLUMBING","providerId":8}'

# 6. Cliente tentando cadastrar serviço → 422
curl -X POST http://localhost:8080/api/v1/services -H "Content-Type: application/json" \
  -d '{"title":"Faxina","price":100.00,"category":"CLEANING","providerId":5}'

# 7. Buscar, PUT e PATCH do serviço → 200
curl http://localhost:8080/api/v1/services/9
curl -X PUT http://localhost:8080/api/v1/services/9 -H "Content-Type: application/json" \
  -d '{"title":"Conserto de vazamento e desentupimento","price":160.00,"category":"PLUMBING","providerId":8}'
curl -X PATCH http://localhost:8080/api/v1/services/9 -H "Content-Type: application/json" -d '{"price":175.50}'

# 8. Serviços do prestador
curl http://localhost:8080/api/v1/users/8/services

# 9. Excluir → 204; buscar de novo → 404
curl -i -X DELETE http://localhost:8080/api/v1/services/9
curl http://localhost:8080/api/v1/services/9

# 10. Id em formato inválido → 400
curl http://localhost:8080/api/v1/users/abc
```

> Os ids 8 e 9 valem para um banco recém-criado. Se o banco já foi usado, troque pelos ids devolvidos nos passos 2
> e 5. Para zerar: `docker compose down -v && docker compose up -d`.

---

## Slide 8: Trechos de código principais (1:30)

**Controller:** só HTTP, sem regra de negócio:

```java
@PostMapping
public ResponseEntity<ServiceResponse> create(@Valid @RequestBody ServiceRequest request) {
    ServiceResponse created = serviceOfferingService.create(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}").buildAndExpand(created.id()).toUri();
    return ResponseEntity.created(location).body(created);
}
```

**Service:** regra de negócio (só PROVIDER ativo tem serviços):

```java
private User getProvider(Long providerId) {
    User provider = userRepository.findById(providerId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuário", providerId));
    if (provider.getRole() != UserRole.PROVIDER) {
        throw new BusinessException("O usuário " + providerId + " não é um prestador (PROVIDER) ...");
    }
    ...
}
```

**Repository:** query methods derivados, sem SQL:

```java
boolean existsByEmail(String email);
Page<User> findByFullNameContainingIgnoreCaseAndRole(String name, UserRole role, Pageable pageable);
List<ServiceOffering> findByProviderIdAndActiveTrue(Long providerId);
```

**GlobalExceptionHandler:** um único ponto que traduz exceções em status HTTP:

```java
@ExceptionHandler(BusinessException.class)
public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
    return build(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), request, List.of());
}
```

---

## Slide 9: Qualidade e testes (0:30)

- Teste de integração `ServiceOfferingFlowTest` (`@SpringBootTest` + MockMvc): 201 → 200 → 404 → 400 → 204 e 422.
- Senhas com BCrypt; a resposta nunca contém `password`/`passwordHash`.
- `@EntityGraph` nas listagens de serviços para evitar o problema N+1 ao buscar o nome do prestador.

---

## Slide 10: Próximos passos (0:30)

- **Contratos (`service_requests`):** cliente solicita um serviço; status PENDING → ACCEPTED → DONE/CANCELED.
- **Avaliações (`reviews`):** nota de 1 a 5 e comentário após o contrato concluído; média no perfil do prestador.
- **Autenticação JWT** com Spring Security: login, perfis PROVIDER/CLIENT protegendo os endpoints.
- Testcontainers nos testes e deploy com Docker.

**Encerramento:** "Obrigado! Perguntas?"
