package com.servicehub;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reproduz, na mesma ordem, os 15 passos da bancada de testes do professor (Mapa de Construção):
 * cadastro e login de prestador e cliente, publicação, contratação, aceite, início, conclusão, avaliação
 * e os erros 401, 403 e 409 em ProblemDetail.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ServiceRequestFlowTest {

    private static final String PASSWORD = "Senha123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("ciclo completo da bancada: 15 passos do Mapa com os status codes esperados")
    void deveExecutarCicloCompletoDaBancada() throws Exception {
        // 1. API no ar
        mockMvc.perform(get("/api/v1/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"));

        // 2 a 5. Cadastro e login
        long providerId = register("João Prestador", "prestador@bancada.servicehub", "PROVIDER");
        register("Maria Cliente", "cliente@bancada.servicehub", "CLIENT");
        String providerToken = login("prestador@bancada.servicehub");
        String clientToken = login("cliente@bancada.servicehub");

        // 6. Prestador publica serviço (providerId vem do token)
        String service = perform(post("/api/v1/services"), providerToken, """
                {"title": "Instalação elétrica residencial", "description": "Tomadas, disjuntores e fiação",
                 "price": 150.0, "category": "ELETRICA"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.providerId").value(providerId))
                .andReturn().getResponse().getContentAsString();
        long serviceId = objectMapper.readTree(service).get("id").asLong();

        // 7. Cliente contrata: ordem PENDING com o preço copiado do serviço
        String scheduledAt = LocalDateTime.now().plusDays(7).withHour(9).withMinute(0).withSecond(0).withNano(0)
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String order = perform(post("/api/v1/service-requests"), clientToken, """
                {"serviceId": %d, "scheduledAt": "%s", "notes": "Apartamento 302"}
                """.formatted(serviceId, scheduledAt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalPrice").value(150.0))
                .andReturn().getResponse().getContentAsString();
        long requestId = objectMapper.readTree(order).get("id").asLong();

        // 8 a 10. Prestador aceita, inicia e conclui
        for (String next : new String[]{"ACCEPTED", "IN_PROGRESS", "COMPLETED"}) {
            changeStatus(requestId, providerToken, next)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(next));
        }

        // 11. Cliente avalia
        perform(post("/api/v1/service-requests/{id}/reviews", requestId), clientToken, """
                {"rating": 5, "comment": "Pontual e caprichoso."}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5));

        // 12. Avaliações do serviço são públicas e paginadas
        mockMvc.perform(get("/api/v1/services/{id}/reviews", serviceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].rating").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        // 13. Sem token: 401
        perform(post("/api/v1/services"), null, "{\"title\": \"Teste\", \"price\": 10, \"category\": \"OUTROS\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:unauthorized"));

        // 14. Cliente publicando serviço: 403
        perform(post("/api/v1/services"), clientToken, "{\"title\": \"Teste\", \"price\": 10, \"category\": \"OUTROS\"}")
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:forbidden"));

        // 15. Ordem concluída não volta a PENDING: 409
        changeStatus(requestId, providerToken, "PENDING")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:invalid-transition"))
                .andExpect(jsonPath("$.detail").value("Não é possível mudar de COMPLETED para PENDING."));
    }

    @Test
    @DisplayName("RN09: avaliação antes de COMPLETED ou repetida responde 409")
    void deveRecusarAvaliacaoForaDaRegra() throws Exception {
        register("Prestador RN09", "prestador.rn09@servicehub.com", "PROVIDER");
        register("Cliente RN09", "cliente.rn09@servicehub.com", "CLIENT");
        String providerToken = login("prestador.rn09@servicehub.com");
        String clientToken = login("cliente.rn09@servicehub.com");

        long serviceId = idOf(perform(post("/api/v1/services"), providerToken,
                "{\"title\": \"Faxina\", \"price\": 100, \"category\": \"LIMPEZA\"}"));
        long requestId = idOf(perform(post("/api/v1/service-requests"), clientToken,
                "{\"serviceId\": %d}".formatted(serviceId)));

        String review = "{\"rating\": 4}";
        perform(post("/api/v1/service-requests/{id}/reviews", requestId), clientToken, review)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:business-rule"));

        for (String next : new String[]{"ACCEPTED", "IN_PROGRESS", "COMPLETED"}) {
            changeStatus(requestId, providerToken, next).andExpect(status().isOk());
        }
        perform(post("/api/v1/service-requests/{id}/reviews", requestId), providerToken, review)
                .andExpect(status().isForbidden());
        perform(post("/api/v1/service-requests/{id}/reviews", requestId), clientToken, review)
                .andExpect(status().isCreated());
        perform(post("/api/v1/service-requests/{id}/reviews", requestId), clientToken, review)
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("RN13: o cliente só vê as próprias ordens")
    void deveListarApenasOrdensDoUsuario() throws Exception {
        register("Prestador RN13", "prestador.rn13@servicehub.com", "PROVIDER");
        register("Cliente RN13", "cliente.rn13@servicehub.com", "CLIENT");
        register("Outro Cliente", "outro.rn13@servicehub.com", "CLIENT");
        String providerToken = login("prestador.rn13@servicehub.com");
        String clientToken = login("cliente.rn13@servicehub.com");
        String otherToken = login("outro.rn13@servicehub.com");

        long serviceId = idOf(perform(post("/api/v1/services"), providerToken,
                "{\"title\": \"Formatação\", \"price\": 120, \"category\": \"SUPORTE_TECNICO\"}"));
        long requestId = idOf(perform(post("/api/v1/service-requests"), clientToken,
                "{\"serviceId\": %d}".formatted(serviceId)));

        mockMvc.perform(get("/api/v1/service-requests").header("Authorization", clientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
        mockMvc.perform(get("/api/v1/service-requests").header("Authorization", otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
        mockMvc.perform(get("/api/v1/service-requests/{id}", requestId).header("Authorization", otherToken))
                .andExpect(status().isForbidden());
    }

    private long register(String name, String email, String role) throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "%s", "email": "%s", "password": "%s", "role": "%s"}
                                """.formatted(name, email, PASSWORD, role)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value(role))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private String login(String email) throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(response).get("accessToken").asText();
    }

    private ResultActions changeStatus(long requestId, String token, String status) throws Exception {
        return perform(patch("/api/v1/service-requests/{id}/status", requestId), token,
                "{\"status\": \"%s\"}".formatted(status));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String token, String body)
            throws Exception {
        if (token != null) {
            request.header("Authorization", token);
        }
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long idOf(ResultActions result) throws Exception {
        String response = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }
}
