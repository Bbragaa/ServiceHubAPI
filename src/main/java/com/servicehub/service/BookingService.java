package com.servicehub.service;

import com.servicehub.dto.BookingResponse;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.Booking;
import com.servicehub.model.ServiceOffering;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.BookingRepository;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BookingService {

    private final BookingRepository bookingRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final UserRepository userRepository;

    public BookingService(BookingRepository bookingRepository, ServiceOfferingRepository serviceRepository,
                          UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
    }

    /** Regras: o serviço precisa estar ativo e quem contrata precisa ser um CLIENT ativo. */
    public BookingResponse book(Long serviceId, Long clientId) {
        ServiceOffering service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Serviço", serviceId));
        if (!Boolean.TRUE.equals(service.getActive())) {
            throw new BusinessException("O serviço " + serviceId + " está inativo e não pode ser contratado");
        }
        User client = userRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", clientId));
        if (client.getRole() != UserRole.CLIENT || !Boolean.TRUE.equals(client.getActive())) {
            throw new BusinessException("Apenas clientes (CLIENT) ativos podem contratar serviços");
        }

        Booking booking = new Booking();
        booking.setService(service);
        booking.setClient(client);
        booking.setTotalPrice(service.getPrice());
        return BookingResponse.from(bookingRepository.save(booking));
    }
}
