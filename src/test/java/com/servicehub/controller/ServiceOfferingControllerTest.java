package com.servicehub.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.servicehub.config.SecurityConfig;
import com.servicehub.dto.ServiceRequest;
import com.servicehub.dto.ServiceResponse;
import com.servicehub.model.ServiceCategory;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.UserRepository;
import com.servicehub.security.JwtService;
import com.servicehub.security.ProblemResponseWriter;
import com.servicehub.service.ServiceOfferingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Camada web isolada: SecurityFilterChain real, @PreAuthorize real e ServiceOfferingService mockado. */
@WebMvcTest(ServiceOfferingController.class)
@Import({SecurityConfig.class, ProblemResponseWriter.class})
class ServiceOfferingControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    // Nome explícito para o @serviceOfferingService.isOwner(...) das expressões @PreAuthorize achar o mock
    @MockitoBean(name = "serviceOfferingService")
    ServiceOfferingService serviceOfferingService;

    @MockitoBean
    JwtService jwtService;

    @MockitoBean
    UserRepository userRepository;

    private final User provider = account(1L, UserRole.PROVIDER);
    private final User client = account(5L, UserRole.CLIENT);

    @Test
    @DisplayName("POST /api/v1/services deve retornar 401 sem autenticação")
    void deveRetornar401QuandoSemAutenticacao() throws Exception {
        mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON).content(json(validRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:unauthorized"));
    }

    @Test
    @DisplayName("GET /api/v1/services/{id} deve ser público")
    void deveRetornarServicoSemAutenticacao() throws Exception {
        when(serviceOfferingService.findById(1L)).thenReturn(response(1L, "Instalação elétrica residencial"));

        mockMvc.perform(get("/api/v1/services/1")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/v1/services/{id} deve retornar 200 com o JSON do serviço para um CLIENT")
    void deveRetornarServicoQuandoClienteAutenticado() throws Exception {
        when(serviceOfferingService.findById(1L)).thenReturn(response(1L, "Instalação elétrica residencial"));

        mockMvc.perform(get("/api/v1/services/1").with(user(client)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Instalação elétrica residencial"))
                .andExpect(jsonPath("$.providerId").value(1));
    }

    @Test
    @DisplayName("POST /api/v1/services deve retornar 403 quando CLIENT tenta cadastrar serviço")
    void deveRetornar403QuandoClienteCadastraServico() throws Exception {
        mockMvc.perform(post("/api/v1/services").with(user(client))
                        .contentType(MediaType.APPLICATION_JSON).content(json(validRequest())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verify(serviceOfferingService, never()).create(any(), any());
    }

    @Test
    @DisplayName("POST /api/v1/services deve retornar 201 e Location quando PROVIDER cadastra o próprio serviço")
    void deveCriarServicoQuandoPrestadorCadastraParaSiMesmo() throws Exception {
        when(serviceOfferingService.create(any(ServiceRequest.class), eq(1L))).thenReturn(response(10L, "Troca de chuveiro"));

        mockMvc.perform(post("/api/v1/services").with(user(provider))
                        .contentType(MediaType.APPLICATION_JSON).content(json(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/services/10")))
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    @DisplayName("POST /api/v1/services deve retornar 400 com a lista de campos inválidos")
    void deveRetornar400QuandoCamposInvalidos() throws Exception {
        mockMvc.perform(post("/api/v1/services").with(user(provider))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\", \"price\": 0, \"category\": \"ELETRICA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("title")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("price")));
    }

    @Test
    @DisplayName("DELETE /api/v1/services/{id} deve retornar 403 quando PROVIDER não é dono do serviço")
    void deveRetornar403QuandoPrestadorExcluiServicoDeOutro() throws Exception {
        when(serviceOfferingService.isOwner(3L, 1L)).thenReturn(false);

        mockMvc.perform(delete("/api/v1/services/3").with(user(provider)))
                .andExpect(status().isForbidden());
        verify(serviceOfferingService, never()).delete(any());
    }

    private String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    private static ServiceRequest validRequest() {
        return new ServiceRequest("Troca de chuveiro", null, new BigDecimal("80.00"), ServiceCategory.ELETRICA);
    }

    private static ServiceResponse response(Long id, String title) {
        return new ServiceResponse(id, title, null, new BigDecimal("80.00"), ServiceCategory.ELETRICA, true, 1L,
                "Carlos Eduardo Souza", LocalDateTime.now(), LocalDateTime.now());
    }

    private static User account(Long id, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setEmail("usuario" + id + "@servicehub.com");
        user.setPasswordHash("hash");
        user.setRole(role);
        return user;
    }
}
