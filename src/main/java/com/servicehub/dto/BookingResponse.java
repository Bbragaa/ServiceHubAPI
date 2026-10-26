package com.servicehub.dto;

import com.servicehub.model.Booking;
import com.servicehub.model.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long serviceId,
        String serviceTitle,
        Long clientId,
        String clientName,
        BookingStatus status,
        BigDecimal totalPrice,
        LocalDateTime createdAt
) {

    public static BookingResponse from(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getService().getId(), booking.getService().getTitle(),
                booking.getClient().getId(), booking.getClient().getFullName(), booking.getStatus(),
                booking.getTotalPrice(), booking.getCreatedAt());
    }
}
