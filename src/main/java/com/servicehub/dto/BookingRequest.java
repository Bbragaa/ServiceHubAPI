package com.servicehub.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Abertura de ordem de serviço (POST /api/v1/service-requests). Quem contrata é o usuário do token")
public record BookingRequest(

        @Schema(description = "Id do serviço contratado", example = "12", requiredMode = REQUIRED)
        @NotNull
        @Positive
        Long serviceId,

        @Schema(description = "Data e hora desejadas (no futuro)", example = "2026-12-20T09:00:00")
        @Future
        LocalDateTime scheduledAt,

        @Schema(description = "Observações para o prestador", example = "Apartamento 302, interfone 3021",
                maxLength = 1000)
        @Size(max = 1000)
        String notes
) {
}
