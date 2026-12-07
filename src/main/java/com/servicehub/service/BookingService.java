package com.servicehub.service;

import com.servicehub.dto.BookingRequest;
import com.servicehub.dto.BookingResponse;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.InvalidParameterException;
import com.servicehub.exception.InvalidStateTransitionException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.Booking;
import com.servicehub.model.BookingStatus;
import com.servicehub.model.ServiceOffering;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.BookingRepository;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import com.servicehub.util.TextSanitizer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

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

    /** POST /api/v1/service-requests: quem contrata é sempre o usuário autenticado. */
    public BookingResponse create(BookingRequest request, Long clientId) {
        return open(request.serviceId(), clientId, request.scheduledAt(), request.notes());
    }

    /** Usado pela mutation bookService do GraphQL. */
    public BookingResponse book(Long serviceId, Long clientId) {
        return open(serviceId, clientId, null, null);
    }

    @Transactional(readOnly = true)
    public BookingResponse findById(Long id, User currentUser) {
        Booking booking = getBooking(id);
        ensureParticipant(booking, currentUser);
        return BookingResponse.from(booking);
    }

    /**
     * RN13: ADMIN vê todas as ordens; os demais só as que participam.
     * role = "client" ou "provider" restringe a um dos lados; null traz os dois.
     */
    @Transactional(readOnly = true)
    public Page<BookingResponse> findAll(User currentUser, String role, BookingStatus status, Pageable pageable) {
        if (currentUser.getRole() == UserRole.ADMIN) {
            return bookingRepository.findAllByStatus(status, pageable).map(BookingResponse::from);
        }
        boolean asClient = role == null || role.equalsIgnoreCase("client");
        boolean asProvider = role == null || role.equalsIgnoreCase("provider");
        if (!asClient && !asProvider) {
            throw new InvalidParameterException("role", "deve ser client ou provider");
        }
        return bookingRepository.findByParticipant(currentUser.getId(), asClient, asProvider, status, pageable)
                .map(BookingResponse::from);
    }

    /**
     * RN08: tabela da seção 4 do Mapa. Quem não participa da ordem recebe 403 antes de a transição ser avaliada;
     * transição fora da máquina de estados é 409; transição válida feita pela pessoa errada é 403.
     */
    public BookingResponse changeStatus(Long id, BookingStatus target, User currentUser) {
        Booking booking = getBooking(id);
        ensureParticipant(booking, currentUser);

        BookingStatus current = booking.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(current, target);
        }
        if (!isAllowedToMove(booking, target, currentUser)) {
            throw new AccessDeniedException("Você não pode mudar esta ordem para " + target);
        }

        booking.setStatus(target);
        return BookingResponse.from(bookingRepository.saveAndFlush(booking));
    }

    /**
     * RN06: CLIENT e PROVIDER contratam; ADMIN não abre ordens; ninguém contrata o próprio serviço;
     * o serviço precisa estar ativo. RN07: totalPrice é uma cópia do preço atual do serviço.
     */
    private BookingResponse open(Long serviceId, Long clientId, LocalDateTime scheduledAt, String notes) {
        ServiceOffering service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Serviço", serviceId));
        if (!Boolean.TRUE.equals(service.getActive())) {
            throw new BusinessException("O serviço " + serviceId + " está inativo e não pode ser contratado");
        }
        User client = userRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", clientId));
        if (client.getRole() == UserRole.ADMIN) {
            throw new AccessDeniedException("ADMIN não abre ordens de serviço");
        }
        if (!Boolean.TRUE.equals(client.getActive())) {
            throw new BusinessException("Usuários inativos não podem contratar serviços");
        }
        if (service.getProvider().getId().equals(client.getId())) {
            throw new BusinessException("Não é possível contratar o próprio serviço");
        }

        Booking booking = new Booking();
        booking.setService(service);
        booking.setClient(client);
        booking.setTotalPrice(service.getPrice());
        booking.setScheduledAt(scheduledAt);
        booking.setNotes(TextSanitizer.clean(notes));
        return BookingResponse.from(bookingRepository.save(booking));
    }

    /** Aceitar, iniciar e concluir: só o prestador dono. Cancelar: quem abriu a ordem ou o prestador. ADMIN: tudo. */
    private static boolean isAllowedToMove(Booking booking, BookingStatus target, User user) {
        if (user.getRole() == UserRole.ADMIN) {
            return true;
        }
        if (target == BookingStatus.CANCELLED) {
            return isClient(booking, user) || isProvider(booking, user);
        }
        return isProvider(booking, user);
    }

    private Booking getBooking(Long id) {
        return bookingRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ordem de serviço", id));
    }

    private static boolean isClient(Booking booking, User user) {
        return booking.getClient().getId().equals(user.getId());
    }

    private static boolean isProvider(Booking booking, User user) {
        return booking.getService().getProvider().getId().equals(user.getId());
    }

    /** BOLA (OWASP API1): só o cliente da ordem, o prestador do serviço ou um ADMIN enxergam a ordem. */
    private static void ensureParticipant(Booking booking, User user) {
        if (user.getRole() != UserRole.ADMIN && !isClient(booking, user) && !isProvider(booking, user)) {
            throw new AccessDeniedException("Você não participa desta ordem de serviço");
        }
    }
}
