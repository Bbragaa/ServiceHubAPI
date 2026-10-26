package com.servicehub.controller;

import com.servicehub.dto.BookingResponse;
import com.servicehub.dto.ServicePatchRequest;
import com.servicehub.dto.ServiceResponse;
import com.servicehub.dto.UserResponse;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.UserRole;
import com.servicehub.service.BookingService;
import com.servicehub.service.ServiceOfferingService;
import com.servicehub.service.UserService;
import graphql.GraphQLError;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.data.domain.Pageable;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;

import java.util.List;

/**
 * Resolvers do schema.graphqls. Reaproveitam os mesmos services do REST, então regras de negócio,
 * sanitização e @PreAuthorize valem igualmente nos dois endpoints.
 */
@Controller
public class ServiceHubGraphQLController {

    private final UserService userService;
    private final ServiceOfferingService serviceOfferingService;
    private final BookingService bookingService;

    public ServiceHubGraphQLController(UserService userService, ServiceOfferingService serviceOfferingService,
                                       BookingService bookingService) {
        this.userService = userService;
        this.serviceOfferingService = serviceOfferingService;
        this.bookingService = bookingService;
    }

    @QueryMapping
    public List<UserResponse> providers(@Argument String name) {
        return userService.findAll(name, UserRole.PROVIDER, Pageable.unpaged()).getContent();
    }

    @QueryMapping
    public ServiceResponse service(@Argument Long id) {
        return serviceOfferingService.findById(id);
    }

    @QueryMapping
    public List<ServiceResponse> servicesByProvider(@Argument Long providerId) {
        return serviceOfferingService.findByProvider(providerId);
    }

    @MutationMapping
    @PreAuthorize("hasRole('ADMIN') or (hasRole('CLIENT') and #clientId == principal.id)")
    public BookingResponse bookService(@Argument Long serviceId, @Argument Long clientId) {
        return bookingService.book(serviceId, clientId);
    }

    @MutationMapping
    @PreAuthorize("hasRole('ADMIN') or @serviceOfferingService.isOwner(#id, principal.id)")
    public ServiceResponse updateServiceStatus(@Argument Long id, @Argument boolean active) {
        return serviceOfferingService.patch(id, new ServicePatchRequest(null, null, null, null, active));
    }

    // ponytail: uma consulta por prestador (N+1); trocar por @BatchMapping se a lista de prestadores crescer
    @SchemaMapping(typeName = "Provider")
    public List<ServiceResponse> services(UserResponse provider) {
        return serviceOfferingService.findByProvider(provider.id());
    }

    @SchemaMapping(typeName = "Service")
    public UserResponse provider(ServiceResponse service) {
        return userService.findById(service.providerId());
    }

    @SchemaMapping(typeName = "Booking")
    public ServiceResponse service(BookingResponse booking) {
        return serviceOfferingService.findById(booking.serviceId());
    }

    @GraphQlExceptionHandler
    public GraphQLError handleNotFound(ResourceNotFoundException ex, DataFetchingEnvironment env) {
        return GraphQLError.newError().errorType(ErrorType.NOT_FOUND).message(ex.getMessage())
                .path(env.getExecutionStepInfo().getPath()).build();
    }

    @GraphQlExceptionHandler
    public GraphQLError handleBusiness(BusinessException ex, DataFetchingEnvironment env) {
        return GraphQLError.newError().errorType(ErrorType.BAD_REQUEST).message(ex.getMessage())
                .path(env.getExecutionStepInfo().getPath()).build();
    }
}
