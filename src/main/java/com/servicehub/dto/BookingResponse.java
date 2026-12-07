package com.servicehub.dto;

import com.servicehub.model.Booking;
import com.servicehub.model.BookingStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Ordem de serviço")
public record BookingResponse(
        Long id,
        Long serviceId,
        String serviceTitle,
        Long clientId,
        String clientName,
        Long providerId,
        BookingStatus status,
        @Schema(description = "Preço do serviço no momento da contratação", example = "150.00")
        BigDecimal totalPrice,
        LocalDateTime scheduledAt,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static BookingResponse from(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getService().getId(), booking.getService().getTitle(),
                booking.getClient().getId(), booking.getClient().getFullName(),
                booking.getService().getProvider().getId(), booking.getStatus(), booking.getTotalPrice(),
                booking.getScheduledAt(), booking.getNotes(), booking.getCreatedAt(), booking.getUpdatedAt());
    }
}
