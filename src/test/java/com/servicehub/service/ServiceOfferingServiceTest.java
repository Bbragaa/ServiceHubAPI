package com.servicehub.service;

import com.servicehub.dto.ServiceRequest;
import com.servicehub.dto.ServiceResponse;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.ServiceCategory;
import com.servicehub.model.ServiceOffering;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceOfferingServiceTest {

    @Mock
    ServiceOfferingRepository serviceRepository;

    @Mock
    UserRepository userRepository;

    @InjectMocks
    ServiceOfferingService serviceOfferingService;

    @Test
    @DisplayName("deve criar serviço com título sanitizado quando o prestador é PROVIDER ativo")
    void deveCriarServicoComTituloSanitizado() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L, UserRole.PROVIDER)));
        when(serviceRepository.save(any(ServiceOffering.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new ServiceRequest("Instalação <script>alert(1)</script>", null, new BigDecimal("150.00"),
                ServiceCategory.ELECTRICAL, 1L);

        ServiceResponse response = serviceOfferingService.create(request);

        assertThat(response.title()).isEqualTo("Instalação &lt;script&gt;alert(1)&lt;/script&gt;");
        verify(serviceRepository, times(1)).save(any(ServiceOffering.class));
    }

    @Test
    @DisplayName("deve lançar BusinessException quando o providerId pertence a um CLIENT")
    void deveLancarExcecaoQuandoProviderEhCliente() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user(5L, UserRole.CLIENT)));
        var request = new ServiceRequest("Faxina", null, new BigDecimal("100.00"), ServiceCategory.CLEANING, 5L);

        assertThatThrownBy(() -> serviceOfferingService.create(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("não é um prestador");
        verify(serviceRepository, never()).save(any());
    }

    @Test
    @DisplayName("deve lançar BusinessException sem consultar o banco quando minPrice > maxPrice")
    void deveLancarExcecaoQuandoFaixaDePrecoInvertida() {
        assertThatThrownBy(() -> serviceOfferingService.findAll(null, new BigDecimal("200"), new BigDecimal("50"),
                Pageable.unpaged()))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(serviceRepository);
    }

    @Test
    @DisplayName("deve lançar ResourceNotFoundException e não excluir quando o serviço não existe")
    void deveLancarNotFoundQuandoExcluirServicoInexistente() {
        when(serviceRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> serviceOfferingService.delete(99L)).isInstanceOf(ResourceNotFoundException.class);
        verify(serviceRepository, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("isOwner deve consultar o repositório pelo par serviço/prestador")
    void deveIndicarDonoDoServico() {
        when(serviceRepository.existsByIdAndProviderId(3L, 1L)).thenReturn(true);
        when(serviceRepository.existsByIdAndProviderId(3L, 2L)).thenReturn(false);

        assertThat(serviceOfferingService.isOwner(3L, 1L)).isTrue();
        assertThat(serviceOfferingService.isOwner(3L, 2L)).isFalse();
    }

    static User user(Long id, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setFullName("Usuário " + id);
        user.setRole(role);
        return user;
    }
}
