package com.servicehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testa o fluxo do CRUD de serviços de ponta a ponta (controller → service → repository → PostgreSQL).
 * Pré-requisito: banco rodando com "docker compose up -d". Cada teste roda em uma transação
 * que sofre rollback ao final, então os dados do banco não são alterados.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ServiceOfferingFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void crudDeServicos() throws Exception {
        long providerId = createUser("prestador.teste@servicehub.com", "PROVIDER");

        String body = """
                {"title": "Instalação de chuveiro", "description": "Troca completa", "price": 120.00,
                 "category": "ELECTRICAL", "providerId": %d}
                """.formatted(providerId);
        String created = mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/services/")))
                .andExpect(jsonPath("$.providerName").value("Prestador Teste"))
                .andReturn().getResponse().getContentAsString();
        long serviceId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(get("/api/v1/services/{id}", serviceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Instalação de chuveiro"));

        mockMvc.perform(get("/api/v1/services/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\", \"price\": -10, \"category\": \"ELECTRICAL\", \"providerId\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem(containsString("price"))))
                .andExpect(jsonPath("$.details", hasItem(containsString("title"))));

        mockMvc.perform(delete("/api/v1/services/{id}", serviceId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/services/{id}", serviceId))
                .andExpect(status().isNotFound());
    }

    @Test
    void clienteNaoPodeCadastrarServico() throws Exception {
        long clientId = createUser("cliente.teste@servicehub.com", "CLIENT");

        mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Faxina", "price": 100.00, "category": "CLEANING", "providerId": %d}
                                """.formatted(clientId)))
                .andExpect(status().isUnprocessableEntity());
    }

    private long createUser(String email, String role) throws Exception {
        String body = """
                {"fullName": "%s", "email": "%s", "password": "SenhaForte@123", "role": "%s"}
                """.formatted(role.equals("PROVIDER") ? "Prestador Teste" : "Cliente Teste", email, role);
        String response = mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.get("id").asLong();
    }
}
