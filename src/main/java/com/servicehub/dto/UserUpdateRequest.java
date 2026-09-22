package com.servicehub.dto;

import com.servicehub.model.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Atualização parcial (PATCH) de usuário. Todos os campos são opcionais; apenas os enviados são alterados")
public record UserUpdateRequest(

        @Schema(description = "Novo nome completo", example = "Maria Silva Oliveira", maxLength = 100)
        @Size(max = 100)
        @Pattern(regexp = ".*\\S.*", message = "não deve estar em branco")
        String fullName,

        @Schema(description = "Novo e-mail (deve continuar único)", example = "maria.oliveira@servicehub.com")
        @Email
        @Size(max = 255)
        String email,

        @Schema(description = "Nova senha (entre 8 e 72 caracteres)", example = "NovaSenha@456", minLength = 8, maxLength = 72)
        @Size(min = 8, max = 72)
        String password,

        @Schema(description = "Novo telefone com DDD", example = "(11) 91234-5678", maxLength = 20)
        @Size(max = 20)
        @Pattern(regexp = "^[0-9()+\\-\\s]*$", message = "deve conter apenas números, espaços, parênteses, + e -")
        String phone,

        @Schema(description = "Nova apresentação do perfil", example = "Agora também faço instalação de ar-condicionado.",
                maxLength = 1000)
        @Size(max = 1000)
        String bio,

        @Schema(description = "Novo perfil do usuário", example = "CLIENT")
        UserRole role,

        @Schema(description = "Ativa (true) ou desativa (false) o usuário", example = "false")
        Boolean active
) {
}
