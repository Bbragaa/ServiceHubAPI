package com.servicehub;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.servicehub.model.ServiceCategory;
import com.servicehub.model.ServiceOffering;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.BookingRepository;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import com.servicehub.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Teste de integração do endpoint alternativo POST /graphql, autenticado com o mesmo JWT do REST. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GraphQLFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ServiceOfferingRepository serviceRepository;

    @Autowired
    private BookingRepository bookingRepository;

    private User client;
    private User otherClient;
    private ServiceOffering service;

    @BeforeEach
    void setUp() {
        User provider = userRepository.save(user("Prestador GraphQL", "prestador.gql@servicehub.com", UserRole.PROVIDER));
        client = userRepository.save(user("Cliente GraphQL", "cliente.gql@servicehub.com", UserRole.CLIENT));
        otherClient = userRepository.save(user("Outro Cliente", "outro.gql@servicehub.com", UserRole.CLIENT));

        service = new ServiceOffering();
        service.setTitle("Faxina completa");
        service.setPrice(new BigDecimal("200.00"));
        service.setCategory(ServiceCategory.CLEANING);
        service.setProvider(provider);
        service = serviceRepository.save(service);
    }

    @AfterEach
    void tearDown() {
        bookingRepository.deleteAll();
        serviceRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("query providers deve trazer prestador e seus serviços em uma única requisição")
    void deveListarPrestadoresComServicos() throws Exception {
        graphql(client, "{ providers { fullName services { title price } } }")
                .andExpect(jsonPath("$.data.providers[0].fullName").value("Prestador GraphQL"))
                .andExpect(jsonPath("$.data.providers[0].services[0].title").value("Faxina completa"))
                .andExpect(jsonPath("$.data.providers[0].services[0].price").value(200.0));
    }

    @Test
    @DisplayName("mutation bookService deve criar agendamento PENDING com o preço do serviço")
    void deveContratarServicoQuandoClienteAgendaParaSiMesmo() throws Exception {
        graphql(client, "mutation { bookService(serviceId: %d, clientId: %d) { status totalPrice service { title } } }"
                        .formatted(service.getId(), client.getId()))
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andExpect(jsonPath("$.data.bookService.status").value("PENDING"))
                .andExpect(jsonPath("$.data.bookService.totalPrice").value(200.0))
                .andExpect(jsonPath("$.data.bookService.service.title").value("Faxina completa"));

        assertThat(bookingRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("mutation bookService deve ser negada quando o cliente agenda em nome de outro")
    void deveNegarQuandoClienteAgendaEmNomeDeOutro() throws Exception {
        graphql(client, "mutation { bookService(serviceId: %d, clientId: %d) { status } }"
                        .formatted(service.getId(), otherClient.getId()))
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("FORBIDDEN"));

        assertThat(bookingRepository.count()).isZero();
    }

    @Test
    @DisplayName("deve retornar 401 quando /graphql é chamado sem token")
    void deveRetornar401QuandoGraphQLSemToken() throws Exception {
        mockMvc.perform(post("/graphql").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\": \"{ providers { fullName } }\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** POST /graphql autenticado. Erros de GraphQL (inclusive FORBIDDEN) vêm com HTTP 200 no campo "errors". */
    private ResultActions graphql(User user, String query) throws Exception {
        return mockMvc.perform(post("/graphql")
                        .header("Authorization", "Bearer " + jwtService.generateToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("query", query))))
                .andExpect(status().isOk());
    }

    private static User user(String name, String email, UserRole role) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash("hash-nao-usado");
        user.setRole(role);
        return user;
    }
}
