package com.servicehub.service;

import com.servicehub.dto.BookingResponse;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.InvalidStateTransitionException;
import com.servicehub.model.Booking;
import com.servicehub.model.BookingStatus;
import com.servicehub.model.ServiceCategory;
import com.servicehub.model.ServiceOffering;
import com.servicehub.model.UserRole;
import com.servicehub.repository.BookingRepository;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Optional;

import static com.servicehub.service.ServiceOfferingServiceTest.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    BookingRepository bookingRepository;

    @Mock
    ServiceOfferingRepository serviceRepository;

    @Mock
    UserRepository userRepository;

    @InjectMocks
    BookingService bookingService;

    @Test
    @DisplayName("deve criar agendamento PENDING copiando o preço atual do serviço")
    void deveAgendarComPrecoDoServico() {
        when(serviceRepository.findById(10L)).thenReturn(Optional.of(service(true)));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user(5L, UserRole.CLIENT)));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BookingResponse response = bookingService.book(10L, 5L);

        assertThat(response.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.totalPrice()).isEqualByComparingTo("150.00");
        assertThat(response.clientId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("deve recusar agendamento quando o serviço está inativo")
    void deveLancarExcecaoQuandoServicoInativo() {
        when(serviceRepository.findById(10L)).thenReturn(Optional.of(service(false)));

        assertThatThrownBy(() -> bookingService.book(10L, 5L)).isInstanceOf(BusinessException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN06: deve recusar quando o prestador tenta contratar o próprio serviço")
    void deveLancarExcecaoQuandoPrestadorContrataProprioServico() {
        when(serviceRepository.findById(10L)).thenReturn(Optional.of(service(true)));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L, UserRole.PROVIDER)));

        assertThatThrownBy(() -> bookingService.book(10L, 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("próprio serviço");
        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN06: deve permitir que um PROVIDER contrate o serviço de outro prestador")
    void devePermitirQuePrestadorContrateServicoDeOutro() {
        when(serviceRepository.findById(10L)).thenReturn(Optional.of(service(true)));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L, UserRole.PROVIDER)));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BookingResponse response = bookingService.book(10L, 2L);

        assertThat(response.clientId()).isEqualTo(2L);
        assertThat(response.providerId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("RN06: deve negar com 403 quando um ADMIN tenta abrir ordem")
    void deveNegarQuandoAdminAbreOrdem() {
        when(serviceRepository.findById(10L)).thenReturn(Optional.of(service(true)));
        when(userRepository.findById(9L)).thenReturn(Optional.of(user(9L, UserRole.ADMIN)));

        assertThatThrownBy(() -> bookingService.book(10L, 9L)).isInstanceOf(AccessDeniedException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN08: o prestador dono deve conseguir aceitar uma ordem PENDING")
    void devePermitirQuePrestadorAceiteOrdemPendente() {
        when(bookingRepository.findById(30L)).thenReturn(Optional.of(booking(BookingStatus.PENDING)));
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BookingResponse response = bookingService.changeStatus(30L, BookingStatus.ACCEPTED, user(1L, UserRole.PROVIDER));

        assertThat(response.status()).isEqualTo(BookingStatus.ACCEPTED);
    }

    @Test
    @DisplayName("RN08: ordem COMPLETED não volta para PENDING (409 invalid-transition)")
    void deveLancarExcecaoQuandoOrdemConcluidaVoltaParaPendente() {
        when(bookingRepository.findById(30L)).thenReturn(Optional.of(booking(BookingStatus.COMPLETED)));

        assertThatThrownBy(() -> bookingService.changeStatus(30L, BookingStatus.PENDING, user(1L, UserRole.PROVIDER)))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessage("Não é possível mudar de COMPLETED para PENDING.");
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("RN08: o cliente não pode aceitar a própria ordem (403)")
    void deveNegarQuandoClienteAceitaOrdem() {
        when(bookingRepository.findById(30L)).thenReturn(Optional.of(booking(BookingStatus.PENDING)));

        assertThatThrownBy(() -> bookingService.changeStatus(30L, BookingStatus.ACCEPTED, user(5L, UserRole.CLIENT)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("RN08: o cliente pode cancelar a própria ordem PENDING")
    void devePermitirQueClienteCanceleOrdemPendente() {
        when(bookingRepository.findById(30L)).thenReturn(Optional.of(booking(BookingStatus.PENDING)));
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BookingResponse response = bookingService.changeStatus(30L, BookingStatus.CANCELLED, user(5L, UserRole.CLIENT));

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    @DisplayName("RN13: quem não participa da ordem recebe 403 antes de a transição ser avaliada")
    void deveNegarQuandoTerceiroMudaStatus() {
        when(bookingRepository.findById(30L)).thenReturn(Optional.of(booking(BookingStatus.COMPLETED)));

        assertThatThrownBy(() -> bookingService.changeStatus(30L, BookingStatus.PENDING, user(7L, UserRole.CLIENT)))
                .isInstanceOf(AccessDeniedException.class);
    }

    private static Booking booking(BookingStatus status) {
        Booking booking = new Booking();
        booking.setId(30L);
        booking.setService(service(true));
        booking.setClient(user(5L, UserRole.CLIENT));
        booking.setTotalPrice(new BigDecimal("150.00"));
        booking.setStatus(status);
        return booking;
    }

    private static ServiceOffering service(boolean active) {
        ServiceOffering service = new ServiceOffering();
        service.setId(10L);
        service.setTitle("Instalação elétrica");
        service.setPrice(new BigDecimal("150.00"));
        service.setCategory(ServiceCategory.ELETRICA);
        service.setActive(active);
        service.setProvider(user(1L, UserRole.PROVIDER));
        return service;
    }
}
