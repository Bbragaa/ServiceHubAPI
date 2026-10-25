package com.servicehub.dto;

import com.servicehub.model.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Dados para cadastrar (POST) ou substituir por completo (PUT) um usuário")
public record UserRequest(

        @Schema(description = "Nome completo do usuário", example = "Maria Silva", requiredMode = REQUIRED, maxLength = 100)
        @NotBlank
        @Size(max = 100)
        String fullName,

        @Schema(description = "E-mail único, usado como login", example = "maria@servicehub.com", requiredMode = REQUIRED)
        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @Schema(description = "Senha em texto puro (entre 8 e 72 caracteres). É armazenada apenas como hash BCrypt e nunca é devolvida",
                example = "SenhaForte@123", requiredMode = REQUIRED, minLength = 8, maxLength = 72)
        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @Schema(description = "Telefone de contato com DDD", example = "(11) 98765-4321", maxLength = 20)
        @Size(max = 20)
        @Pattern(regexp = "^[0-9()+\\-\\s]*$", message = "deve conter apenas números, espaços, parênteses, + e -")
        String phone,

        @Schema(description = "Apresentação do usuário exibida no perfil",
                example = "Eletricista com 10 anos de experiência em instalações residenciais.", maxLength = 1000)
        @Size(max = 1000)
        String bio,

        @Schema(description = "Perfil do usuário: PROVIDER (prestador) ou CLIENT (cliente). ADMIN não pode ser escolhido no cadastro", example = "PROVIDER",
                requiredMode = REQUIRED)
        @NotNull
        UserRole role
) {
}
