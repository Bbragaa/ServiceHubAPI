package com.servicehub.service;

import com.servicehub.dto.UserRequest;
import com.servicehub.dto.UserResponse;
import com.servicehub.dto.UserUpdateRequest;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.ConflictException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    ServiceOfferingRepository serviceRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @InjectMocks
    UserService userService;

    @Test
    @DisplayName("deve gravar hash BCrypt e e-mail normalizado quando o cadastro é válido")
    void deveCriarUsuarioComSenhaCriptografada() {
        var request = new UserRequest("  Maria Silva ", " Maria@ServiceHub.com ", "SenhaForte@123", null, null,
                UserRole.CLIENT);
        when(userRepository.existsByEmail("maria@servicehub.com")).thenReturn(false);
        when(passwordEncoder.encode("SenhaForte@123")).thenReturn("$2a$10$hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.create(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("$2a$10$hash");
        assertThat(response.email()).isEqualTo("maria@servicehub.com");
        assertThat(response.fullName()).isEqualTo("Maria Silva");
    }

    @Test
    @DisplayName("deve lançar ConflictException e não salvar quando o e-mail já existe")
    void deveLancarConflitoQuandoEmailDuplicado() {
        var request = new UserRequest("Maria", "maria@servicehub.com", "SenhaForte@123", null, null, UserRole.CLIENT);
        when(userRepository.existsByEmail("maria@servicehub.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("já está cadastrado");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("deve recusar cadastro público com perfil ADMIN")
    void deveLancarExcecaoQuandoCadastroComoAdmin() {
        var request = new UserRequest("Intruso", "x@servicehub.com", "SenhaForte@123", null, null, UserRole.ADMIN);

        assertThatThrownBy(() -> userService.create(request)).isInstanceOf(BusinessException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("deve lançar ResourceNotFoundException quando o id não existe")
    void deveLancarNotFoundQuandoUsuarioNaoExiste() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("deve impedir que prestador com serviços vire CLIENT")
    void deveLancarExcecaoQuandoPrestadorComServicosViraCliente() {
        User provider = new User();
        provider.setId(1L);
        provider.setRole(UserRole.PROVIDER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(serviceRepository.existsByProviderId(1L)).thenReturn(true);
        var patch = new UserUpdateRequest(null, null, null, null, null, UserRole.CLIENT, null);

        assertThatThrownBy(() -> userService.patch(1L, patch)).isInstanceOf(BusinessException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }
}
