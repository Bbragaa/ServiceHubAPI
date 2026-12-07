package com.servicehub.dto;

import com.servicehub.model.BookingStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(description = "Novo status da ordem (PATCH /api/v1/service-requests/{id}/status)")
public record BookingStatusRequest(

        @Schema(description = "Status de destino", example = "ACCEPTED", requiredMode = REQUIRED)
        @NotNull
        BookingStatus status
) {
}
