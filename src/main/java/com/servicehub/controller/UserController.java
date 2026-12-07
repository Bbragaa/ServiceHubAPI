package com.servicehub.controller;

import com.servicehub.dto.ServiceResponse;
import com.servicehub.dto.UserRequest;
import com.servicehub.dto.UserResponse;
import com.servicehub.dto.UserUpdateRequest;
import com.servicehub.model.UserRole;
import com.servicehub.service.ServiceOfferingService;
import com.servicehub.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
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

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Usuários", description = "Cadastro e manutenção de usuários da plataforma: prestadores de serviço "
        + "(PROVIDER) e clientes (CLIENT)")
public class UserController {

    private final UserService userService;
    private final ServiceOfferingService serviceOfferingService;

    public UserController(UserService userService, ServiceOfferingService serviceOfferingService) {
        this.userService = userService;
        this.serviceOfferingService = serviceOfferingService;
    }

    @PostMapping
    @Operation(summary = "Cadastrar novo usuário",
            description = "Cria um prestador (role PROVIDER) ou cliente (role CLIENT). O e-mail é normalizado para "
                    + "minúsculas e deve ser único. A senha é gravada somente como hash BCrypt e nunca aparece na "
                    + "resposta. Retorna o usuário criado e o header Location com a URI do novo recurso.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuário cadastrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes, e-mail inválido, senha "
                    + "curta, role inexistente ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Já existe um usuário cadastrado com este e-mail",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        UserResponse created = userService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Listar usuários com paginação e filtros",
            description = "Retorna uma página de usuários. Pode filtrar por trecho do nome (sem diferenciar "
                    + "maiúsculas/minúsculas) e/ou por perfil (PROVIDER ou CLIENT). Use page (começa em 0), size "
                    + "e sort (ex.: sort=fullName,asc) para paginar e ordenar. Padrão: 10 itens ordenados por id.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de usuários retornada (pode vir vazia)"),
            @ApiResponse(responseCode = "400", description = "Valor de role inexistente ou campo de ordenação inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Apenas ADMIN pode listar usuários",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PagedModel<UserResponse>> findAll(
            @Parameter(description = "Trecho do nome do usuário a buscar", example = "Silva", required = false)
            @RequestParam(required = false) String name,
            @Parameter(description = "Perfil do usuário", example = "PROVIDER", required = false)
            @RequestParam(required = false) UserRole role,
            @ParameterObject @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(new PagedModel<>(userService.findAll(name, role, pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar usuário por id",
            description = "Retorna os dados públicos de um usuário específico (sem senha).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário encontrado"),
            @ApiResponse(responseCode = "400", description = "Id em formato inválido (ex.: texto no lugar de número)",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum usuário com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<UserResponse> findById(
            @Parameter(description = "Id do usuário", example = "1", required = true) @PathVariable Long id) {
        return ResponseEntity.ok(userService.findById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Substituir todos os dados de um usuário",
            description = "Atualização completa: todos os campos obrigatórios devem ser enviados, inclusive uma nova "
                    + "senha. Campos opcionais omitidos (phone, bio) são apagados. O novo e-mail não pode pertencer "
                    + "a outro usuário, e um prestador com serviços cadastrados não pode mudar para CLIENT.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário substituído com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, JSON malformado ou id em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum usuário com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "O e-mail informado já pertence a outro usuário",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Prestador com serviços cadastrados tentando virar CLIENT",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Só o próprio usuário ou um ADMIN pode alterar, e só ADMIN concede o perfil ADMIN",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or (#id == principal.id and #request.role() != T(com.servicehub.model.UserRole).ADMIN)")
    public ResponseEntity<UserResponse> update(
            @Parameter(description = "Id do usuário a substituir", example = "1", required = true) @PathVariable Long id,
            @Valid @RequestBody UserRequest request) {
        return ResponseEntity.ok(userService.update(id, request));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Atualizar parcialmente um usuário",
            description = "Altera apenas os campos enviados no corpo; os demais permanecem como estão. Permite também "
                    + "ativar/desativar o usuário pelo campo active. Aplica as mesmas regras do PUT (e-mail único e "
                    + "troca de perfil).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Algum campo enviado é inválido, JSON malformado ou id "
                    + "em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum usuário com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "O novo e-mail já pertence a outro usuário",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Prestador com serviços cadastrados tentando virar CLIENT",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Só o próprio usuário ou um ADMIN pode alterar, e só ADMIN concede o perfil ADMIN",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or (#id == principal.id and #request.role() != T(com.servicehub.model.UserRole).ADMIN)")
    public ResponseEntity<UserResponse> patch(
            @Parameter(description = "Id do usuário a atualizar", example = "1", required = true) @PathVariable Long id,
            @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.patch(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir usuário",
            description = "Remove o usuário definitivamente. Se for um prestador, todos os serviços dele também são "
                    + "removidos (ON DELETE CASCADE). Para apenas suspender o usuário, prefira PATCH com active=false.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Usuário excluído; sem corpo na resposta"),
            @ApiResponse(responseCode = "400", description = "Id em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum usuário com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Apenas ADMIN pode excluir usuários",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id do usuário a excluir", example = "7", required = true) @PathVariable Long id) {
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/services")
    @Operation(summary = "Listar serviços ativos de um prestador",
            description = "Retorna todos os serviços ativos oferecidos pelo usuário informado. Para um CLIENT, ou "
                    + "para um prestador sem serviços, a lista vem vazia.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de serviços do prestador (pode vir vazia)",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ServiceResponse.class)))),
            @ApiResponse(responseCode = "400", description = "Id em formato inválido",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Nenhum usuário com o id informado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Erro interno inesperado",
                    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<List<ServiceResponse>> findServicesByProvider(
            @Parameter(description = "Id do usuário prestador", example = "1", required = true) @PathVariable Long id) {
        return ResponseEntity.ok(serviceOfferingService.findByProvider(id));
    }
}
