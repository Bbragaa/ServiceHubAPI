package com.servicehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de integração do fluxo de serviços de ponta a ponta (filtro JWT → controller → service → repository → H2):
 * cadastro, login, chamadas com Bearer e as respostas 401/403 da segurança. Cada teste roda em uma
 * transação que sofre rollback ao final.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ServiceOfferingFlowTest {

    private static final String PASSWORD = "SenhaForte@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("fluxo completo: prestador faz login, cria, busca e exclui o próprio serviço")
    void deveExecutarCrudDeServicosComTokenDoPrestador() throws Exception {
        long providerId = createUser("prestador.teste@servicehub.com", "PROVIDER");
        String token = login("prestador.teste@servicehub.com");

        // Sem providerId no corpo: o prestador vem do token (RN04)
        String body = """
                {"title": "Instalação de chuveiro", "description": "Troca completa", "price": 120.00,
                 "category": "ELETRICA"}
                """;
        String created = mockMvc.perform(post("/api/v1/services").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/services/")))
                .andExpect(jsonPath("$.providerId").value(providerId))
                .andExpect(jsonPath("$.providerName").value("Prestador Teste"))
                .andReturn().getResponse().getContentAsString();
        long serviceId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(get("/api/v1/services/{id}", serviceId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Instalação de chuveiro"));

        mockMvc.perform(get("/api/v1/services/{id}", 999_999).header("Authorization", token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(post("/api/v1/services").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\", \"price\": -10, \"category\": \"ELETRICA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("price")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("title")));

        mockMvc.perform(delete("/api/v1/services/{id}", serviceId).header("Authorization", token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/services/{id}", serviceId).header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("deve retornar 401 quando a rota protegida é chamada sem token ou com token adulterado")
    void deveRetornar401QuandoSemTokenValido() throws Exception {
        String body = "{\"title\": \"Teste\", \"price\": 10, \"category\": \"OUTROS\"}";
        mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        createUser("prestador.teste@servicehub.com", "PROVIDER");
        String token = login("prestador.teste@servicehub.com");
        mockMvc.perform(post("/api/v1/services").header("Authorization", token + "x")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("deve retornar 401 quando a senha do login está errada")
    void deveRetornar401QuandoSenhaErrada() throws Exception {
        createUser("cliente.teste@servicehub.com", "CLIENT");

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"cliente.teste@servicehub.com\", \"password\": \"errada123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:unauthorized"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("deve retornar 403 quando CLIENT tenta cadastrar serviço ou listar usuários")
    void deveRetornar403QuandoClienteAcessaRotaRestrita() throws Exception {
        createUser("cliente.teste@servicehub.com", "CLIENT");
        String token = login("cliente.teste@servicehub.com");

        mockMvc.perform(post("/api/v1/services").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Faxina", "price": 100.00, "category": "LIMPEZA"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:forbidden"))
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/v1/users").header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("deve retornar 409 quando alguém tenta se cadastrar como ADMIN")
    void deveRetornar409QuandoCadastroPublicoComoAdmin() throws Exception {
        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Intruso", "email": "intruso@servicehub.com", "password": "%s", "role": "ADMIN"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("POST /api/v1/auth/register deve cadastrar e nunca devolver a senha")
    void deveCadastrarPeloRegisterSemExporSenha() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Maria Silva", "email": "Maria.Silva@Email.com", "password": "%s", "role": "PROVIDER"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/users/")))
                .andExpect(jsonPath("$.email").value("maria.silva@email.com"))
                .andExpect(jsonPath("$.role").value("PROVIDER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"maria.silva@email.com\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(86400));
    }

    @Test
    @DisplayName("deve responder ao preflight CORS da bancada de testes (http://localhost:5173)")
    void deveLiberarCorsParaBancada() throws Exception {
        mockMvc.perform(options("/api/v1/services")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(options("/api/v1/services")
                        .header("Origin", "http://site-malicioso.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private long createUser(String email, String role) throws Exception {
        String body = """
                {"fullName": "%s", "email": "%s", "password": "%s", "role": "%s"}
                """.formatted(role.equals("PROVIDER") ? "Prestador Teste" : "Cliente Teste", email, PASSWORD, role);
        String response = mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.get("id").asLong();
    }

    /** Faz login e devolve o valor pronto para o header Authorization. */
    private String login(String email) throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("accessToken").asText();
    }
}
