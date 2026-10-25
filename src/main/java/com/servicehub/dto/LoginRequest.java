package com.servicehub.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Credenciais para obter um token JWT")
public record LoginRequest(

        @Schema(description = "E-mail cadastrado", example = "admin@servicehub.com", requiredMode = REQUIRED)
        @NotBlank
        @Email
        String email,

        @Schema(description = "Senha", example = "senha123", requiredMode = REQUIRED)
        @NotBlank
        @Size(max = 72)
        String password
) {
}
