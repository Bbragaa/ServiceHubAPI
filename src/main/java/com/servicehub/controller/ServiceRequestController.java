package com.servicehub.controller;

import com.servicehub.dto.BookingRequest;
import com.servicehub.dto.BookingResponse;
import com.servicehub.dto.BookingStatusRequest;
import com.servicehub.model.BookingStatus;
import com.servicehub.model.User;
import com.servicehub.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/service-requests")
@Tag(name = "Ordens de serviço", description = "Contratação de serviços e acompanhamento do status da ordem")
public class ServiceRequestController {

    private final BookingService bookingService;

    public ServiceRequestController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CLIENT', 'PROVIDER')")
    @Operation(summary = "Contratar um serviço (abrir ordem)",
            description = "Abre uma ordem PENDING para o usuário do token. O preço do serviço é copiado para "
                    + "totalPrice (RN07). Ninguém contrata o próprio serviço e o serviço precisa estar ativo (RN06).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Ordem aberta com status PENDING"),
            @ApiResponse(responseCode = "400", description = "Campos inválidos (ex.: scheduledAt no passado)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "ADMIN não abre ordens",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Serviço não encontrado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Serviço inativo ou do próprio usuário",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest request,
                                                  @AuthenticationPrincipal User currentUser) {
        BookingResponse created = bookingService.create(request, currentUser.getId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Listar as minhas ordens",
            description = "Só as ordens em que o usuário é cliente ou prestador (ADMIN vê todas). Filtros opcionais: "
                    + "status e role=client|provider.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de ordens"),
            @ApiResponse(responseCode = "400", description = "status ou role inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<PagedModel<BookingResponse>> findAll(
            @Parameter(description = "Filtra pelo status da ordem", example = "PENDING")
            @RequestParam(required = false) BookingStatus status,
            @Parameter(description = "client (ordens que contratei) ou provider (ordens que recebi)", example = "client")
            @RequestParam(required = false) String role,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(new PagedModel<>(bookingService.findAll(currentUser, role, status, pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar ordem por id",
            description = "Visível apenas para o cliente da ordem, o prestador do serviço ou um ADMIN (RN13).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ordem encontrada"),
            @ApiResponse(responseCode = "403", description = "Você não participa desta ordem",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Ordem não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<BookingResponse> findById(
            @Parameter(description = "Id da ordem", example = "1") @PathVariable Long id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(bookingService.findById(id, currentUser));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Mudar o status da ordem",
            description = "PENDING → ACCEPTED → IN_PROGRESS → COMPLETED pelo prestador dono; PENDING ou ACCEPTED → "
                    + "CANCELLED por quem abriu a ordem ou pelo prestador. Qualquer outra combinação é 409.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status alterado"),
            @ApiResponse(responseCode = "400", description = "status ausente ou inexistente",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Você não participa da ordem ou não pode fazer esta "
                    + "transição", content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Ordem não encontrada",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Transição inválida (ex.: COMPLETED → PENDING)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<BookingResponse> changeStatus(
            @Parameter(description = "Id da ordem", example = "1") @PathVariable Long id,
            @Valid @RequestBody BookingStatusRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(bookingService.changeStatus(id, request.status(), currentUser));
    }
}
