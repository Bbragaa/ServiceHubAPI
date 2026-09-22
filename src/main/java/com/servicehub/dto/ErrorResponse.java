package com.servicehub.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Formato padrão de erro devolvido por todos os endpoints da API")
public record ErrorResponse(

        @Schema(description = "Momento em que o erro ocorreu", example = "2026-09-22T19:30:00")
        LocalDateTime timestamp,

        @Schema(description = "Código de status HTTP", example = "400")
        int status,

        @Schema(description = "Descrição curta do status HTTP", example = "Bad Request")
        String error,

        @Schema(description = "Mensagem explicando o motivo do erro", example = "Um ou mais campos são inválidos")
        String message,

        @Schema(description = "Caminho da requisição que gerou o erro", example = "/api/v1/users")
        String path,

        @Schema(description = "Detalhes adicionais, como a lista de campos inválidos",
                example = "[\"email: deve ser um endereço de e-mail válido\", \"fullName: não deve estar em branco\"]")
        List<String> details
) {
}
