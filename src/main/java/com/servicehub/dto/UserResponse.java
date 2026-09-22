package com.servicehub.dto;

import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Dados públicos de um usuário. A senha e o hash nunca são expostos")
public record UserResponse(

        @Schema(description = "Identificador do usuário", example = "1")
        Long id,

        @Schema(description = "Nome completo", example = "Maria Silva")
        String fullName,

        @Schema(description = "E-mail", example = "maria@servicehub.com")
        String email,

        @Schema(description = "Telefone de contato", example = "(11) 98765-4321")
        String phone,

        @Schema(description = "Apresentação do perfil", example = "Eletricista com 10 anos de experiência em instalações residenciais.")
        String bio,

        @Schema(description = "Perfil do usuário", example = "PROVIDER")
        UserRole role,

        @Schema(description = "Indica se o usuário está ativo", example = "true")
        Boolean active,

        @Schema(description = "Data de cadastro", example = "2026-09-22T19:30:00")
        LocalDateTime createdAt,

        @Schema(description = "Data da última alteração", example = "2026-09-22T19:45:00")
        LocalDateTime updatedAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getBio(),
                user.getRole(), user.getActive(), user.getCreatedAt(), user.getUpdatedAt());
    }
}
