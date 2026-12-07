package com.servicehub.dto;

import com.servicehub.model.Review;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Avaliação de uma ordem de serviço")
public record ReviewResponse(
        Long id,
        Long requestId,
        Long serviceId,
        Long reviewerId,
        String reviewerName,
        Integer rating,
        String comment,
        LocalDateTime createdAt
) {

    public static ReviewResponse from(Review review) {
        return new ReviewResponse(review.getId(), review.getBooking().getId(),
                review.getBooking().getService().getId(), review.getReviewer().getId(),
                review.getReviewer().getFullName(), review.getRating().intValue(), review.getComment(),
                review.getCreatedAt());
    }
}
