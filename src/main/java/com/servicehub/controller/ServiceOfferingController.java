package com.servicehub.controller;

import com.servicehub.dto.ServicePatchRequest;
import com.servicehub.dto.ServiceRequest;
import com.servicehub.dto.ServiceResponse;
import com.servicehub.model.ServiceCategory;
import com.servicehub.service.ServiceOfferingService;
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
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/services")
@Tag(name = "Serviços", description = "Catálogo de serviços oferecidos pelos prestadores (eletricista, diarista, "
        + "aulas particulares, informática etc.)")
public class ServiceOfferingController {

    private final ServiceOfferingService serviceOfferingService;

    public ServiceOfferingController(ServiceOfferingService serviceOfferingService) {
        this.serviceOfferingService = serviceOfferingService;
    }

    @PostMapping
    @Operation(summary = "Cadastrar novo serviço de um prestador",
            description = "Cria um serviço vinculado ao prestador indicado em providerId. O usuário precisa existir, "
                    + "ter o perfil PROVIDER e estar ativo, e o preço deve ser maior que zero. Retorna o serviço criado "
                    + "e o header Location com a URI do novo recurso.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Serviço cadastrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes, preço menor ou igual a "
                    + "zero, categoria inexistente ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum usuário com o providerId informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "O usuário informado não é PROVIDER ou está inativo",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Apenas ADMIN ou o próprio PROVIDER (providerId igual ao usuário logado)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and #request.providerId() == principal.id)")
    public ResponseEntity<ServiceResponse> create(@Valid @RequestBody ServiceRequest request) {
        ServiceResponse created = serviceOfferingService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Listar serviços com paginação e filtros",
            description = "Retorna uma página do catálogo de serviços, incluindo o nome do prestador. Filtros "
                    + "opcionais e combináveis: categoria e faixa de preço (minPrice/maxPrice, inclusivos). Use page "
                    + "(começa em 0), size e sort (ex.: sort=price,desc). Padrão: 10 itens ordenados por id.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de serviços retornada (pode vir vazia)"),
            @ApiResponse(responseCode = "400", description = "Categoria inexistente, preço em formato inválido ou "
                    + "campo de ordenação inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "minPrice maior que maxPrice",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<PagedModel<ServiceResponse>> findAll(
            @Parameter(description = "Categoria do serviço", example = "ELECTRICAL", required = false)
            @RequestParam(required = false) ServiceCategory category,
            @Parameter(description = "Preço mínimo em reais (inclusivo)", example = "50.00", required = false)
            @RequestParam(required = false) BigDecimal minPrice,
            @Parameter(description = "Preço máximo em reais (inclusivo)", example = "200.00", required = false)
            @RequestParam(required = false) BigDecimal maxPrice,
            @ParameterObject @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(new PagedModel<>(
                serviceOfferingService.findAll(category, minPrice, maxPrice, pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar serviço por id",
            description = "Retorna os detalhes de um serviço específico, incluindo id e nome do prestador.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Serviço encontrado"),
            @ApiResponse(responseCode = "400", description = "Id em formato inválido (ex.: texto no lugar de número)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum serviço com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<ServiceResponse> findById(
            @Parameter(description = "Id do serviço", example = "1", required = true) @PathVariable Long id) {
        return ResponseEntity.ok(serviceOfferingService.findById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Substituir todos os dados de um serviço",
            description = "Atualização completa: título, preço, categoria e providerId são obrigatórios; a descrição "
                    + "omitida é apagada. Se o providerId mudar, o novo usuário também precisa ser um PROVIDER ativo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Serviço substituído com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, JSON malformado ou id em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Serviço ou novo prestador não encontrado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "O novo providerId não é um PROVIDER ativo",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Apenas ADMIN ou o PROVIDER dono do serviço, sem transferi-lo para outro prestador",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or (@serviceOfferingService.isOwner(#id, principal.id) and #request.providerId() == principal.id)")
    public ResponseEntity<ServiceResponse> update(
            @Parameter(description = "Id do serviço a substituir", example = "1", required = true) @PathVariable Long id,
            @Valid @RequestBody ServiceRequest request) {
        return ResponseEntity.ok(serviceOfferingService.update(id, request));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Atualizar parcialmente um serviço",
            description = "Altera apenas os campos enviados (título, descrição, preço, categoria ou active); os demais "
                    + "permanecem. Útil para reajustar o preço ou tirar o serviço do catálogo com active=false. O "
                    + "prestador não pode ser trocado por aqui; use PUT.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Serviço atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Algum campo enviado é inválido (ex.: preço menor ou igual "
                    + "a zero), JSON malformado ou id em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum serviço com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Apenas ADMIN ou o PROVIDER dono do serviço",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @serviceOfferingService.isOwner(#id, principal.id)")
    public ResponseEntity<ServiceResponse> patch(
            @Parameter(description = "Id do serviço a atualizar", example = "1", required = true) @PathVariable Long id,
            @Valid @RequestBody ServicePatchRequest request) {
        return ResponseEntity.ok(serviceOfferingService.patch(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir serviço",
            description = "Remove o serviço do catálogo definitivamente. Para apenas ocultá-lo temporariamente, "
                    + "prefira PATCH com active=false.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Serviço excluído; sem corpo na resposta"),
            @ApiResponse(responseCode = "400", description = "Id em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum serviço com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Apenas ADMIN ou o PROVIDER dono do serviço",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @serviceOfferingService.isOwner(#id, principal.id)")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id do serviço a excluir", example = "8", required = true) @PathVariable Long id) {
        serviceOfferingService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
