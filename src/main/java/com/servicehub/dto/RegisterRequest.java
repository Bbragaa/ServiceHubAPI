package com.servicehub.dto;

import com.servicehub.model.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Dados do cadastro público (POST /api/v1/auth/register)")
public record RegisterRequest(

        @Schema(description = "Nome completo", example = "Maria Silva", requiredMode = REQUIRED, maxLength = 100)
        @NotBlank
        @Size(min = 2, max = 100)
        String fullName,

        @Schema(description = "E-mail único, usado como login", example = "maria.silva@email.com", requiredMode = REQUIRED)
        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @Schema(description = "Senha entre 8 e 72 caracteres. Gravada apenas como hash BCrypt",
                example = "Senha123", requiredMode = REQUIRED, minLength = 8, maxLength = 72)
        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @Schema(description = "CLIENT ou PROVIDER. ADMIN não pode ser escolhido no cadastro", example = "PROVIDER",
                requiredMode = REQUIRED)
        @NotNull
        UserRole role
) {

    /** Reaproveita a mesma regra de criação de usuário do UserService. */
    public UserRequest toUserRequest() {
        return new UserRequest(fullName, email, password, null, null, role);
    }
}
