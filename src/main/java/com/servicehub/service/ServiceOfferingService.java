package com.servicehub.service;

import com.servicehub.dto.ServicePatchRequest;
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
import com.servicehub.util.TextSanitizer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class ServiceOfferingService {

    /** Maior valor que cabe na coluna NUMERIC(10,2). */
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final ServiceOfferingRepository serviceRepository;
    private final UserRepository userRepository;

    public ServiceOfferingService(ServiceOfferingRepository serviceRepository, UserRepository userRepository) {
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
    }

    public ServiceResponse create(ServiceRequest request) {
        validatePrice(request.price());
        ServiceOffering service = new ServiceOffering();
        service.setTitle(TextSanitizer.clean(request.title()));
        service.setDescription(TextSanitizer.clean(request.description()));
        service.setPrice(request.price());
        service.setCategory(request.category());
        service.setProvider(getProvider(request.providerId()));
        return ServiceResponse.from(serviceRepository.save(service));
    }

    @Transactional(readOnly = true)
    public Page<ServiceResponse> findAll(ServiceCategory category, BigDecimal minPrice, BigDecimal maxPrice,
                                         Pageable pageable) {
        BigDecimal min = minPrice != null ? minPrice : BigDecimal.ZERO;
        BigDecimal max = maxPrice != null ? maxPrice : MAX_PRICE;
        if (min.compareTo(max) > 0) {
            throw new BusinessException("minPrice (" + min + ") não pode ser maior que maxPrice (" + max + ")");
        }

        Page<ServiceOffering> services = category == null
                ? serviceRepository.findByPriceBetween(min, max, pageable)
                : serviceRepository.findByCategoryAndPriceBetween(category, min, max, pageable);
        return services.map(ServiceResponse::from);
    }

    @Transactional(readOnly = true)
    public ServiceResponse findById(Long id) {
        return ServiceResponse.from(getService(id));
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> findByProvider(Long providerId) {
        if (!userRepository.existsById(providerId)) {
            throw new ResourceNotFoundException("Usuário", providerId);
        }
        return serviceRepository.findByProviderIdAndActiveTrue(providerId).stream()
                .map(ServiceResponse::from)
                .toList();
    }

    public ServiceResponse update(Long id, ServiceRequest request) {
        ServiceOffering service = getService(id);
        validatePrice(request.price());
        service.setTitle(TextSanitizer.clean(request.title()));
        service.setDescription(TextSanitizer.clean(request.description()));
        service.setPrice(request.price());
        service.setCategory(request.category());
        if (!service.getProvider().getId().equals(request.providerId())) {
            service.setProvider(getProvider(request.providerId()));
        }
        return ServiceResponse.from(serviceRepository.saveAndFlush(service));
    }

    public ServiceResponse patch(Long id, ServicePatchRequest request) {
        ServiceOffering service = getService(id);
        if (request.title() != null) {
            service.setTitle(TextSanitizer.clean(request.title()));
        }
        if (request.description() != null) {
            service.setDescription(TextSanitizer.clean(request.description()));
        }
        if (request.price() != null) {
            validatePrice(request.price());
            service.setPrice(request.price());
        }
        if (request.category() != null) {
            service.setCategory(request.category());
        }
        if (request.active() != null) {
            service.setActive(request.active());
        }
        return ServiceResponse.from(serviceRepository.saveAndFlush(service));
    }

    public void delete(Long id) {
        if (!serviceRepository.existsById(id)) {
            throw new ResourceNotFoundException("Serviço", id);
        }
        serviceRepository.deleteById(id);
    }

    /** Usado nas regras @PreAuthorize: o serviço pertence ao prestador logado? */
    @Transactional(readOnly = true)
    public boolean isOwner(Long serviceId, Long userId) {
        return serviceRepository.existsByIdAndProviderId(serviceId, userId);
    }

    private ServiceOffering getService(Long id) {
        return serviceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Serviço", id));
    }

    /** Regra de negócio: apenas usuários PROVIDER ativos podem oferecer serviços. */
    private User getProvider(Long providerId) {
        User provider = userRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", providerId));
        if (provider.getRole() != UserRole.PROVIDER) {
            throw new BusinessException("O usuário " + providerId + " não é um prestador (PROVIDER) "
                    + "e não pode oferecer serviços");
        }
        if (!Boolean.TRUE.equals(provider.getActive())) {
            throw new BusinessException("O prestador " + providerId + " está inativo e não pode oferecer serviços");
        }
        return provider;
    }

    private static void validatePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            throw new BusinessException("O preço do serviço deve ser maior que zero");
        }
    }
}
