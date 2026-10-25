package com.servicehub.dto;

import com.servicehub.model.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Token JWT emitido no login. Envie no header Authorization: Bearer <token>")
public record LoginResponse(

        @Schema(description = "Token JWT assinado com HS256", example = "eyJhbGciOiJIUzI1NiJ9...")
        String token,

        @Schema(description = "Tipo do token", example = "Bearer")
        String type,

        @Schema(description = "Validade do token em milissegundos", example = "86400000")
        long expiresIn,

        @Schema(description = "Id do usuário autenticado", example = "1")
        Long userId,

        @Schema(description = "Perfil do usuário autenticado", example = "PROVIDER")
        UserRole role
) {
}
