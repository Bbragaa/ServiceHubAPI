package com.servicehub.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Status da API")
public record InfoResponse(

        @Schema(description = "OK quando a API está respondendo", example = "OK")
        String status,

        @Schema(description = "Versão da aplicação", example = "1.0.0")
        String version,

        @Schema(description = "Mensagem informativa", example = "ServiceHub API no ar")
        String message
) {
}
