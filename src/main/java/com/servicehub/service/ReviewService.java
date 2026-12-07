package com.servicehub.service;

import com.servicehub.dto.ReviewRequest;
import com.servicehub.dto.ReviewResponse;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.Booking;
import com.servicehub.model.BookingStatus;
import com.servicehub.model.Review;
import com.servicehub.model.User;
import com.servicehub.repository.BookingRepository;
import com.servicehub.repository.ReviewRepository;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.util.TextSanitizer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final ServiceOfferingRepository serviceRepository;

    public ReviewService(ReviewRepository reviewRepository, BookingRepository bookingRepository,
                         ServiceOfferingRepository serviceRepository) {
        this.reviewRepository = reviewRepository;
        this.bookingRepository = bookingRepository;
        this.serviceRepository = serviceRepository;
    }

    /** RN09: só quem abriu a ordem avalia, só depois de COMPLETED, uma única vez. */
    public ReviewResponse create(Long bookingId, ReviewRequest request, User currentUser) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Ordem de serviço", bookingId));
        if (!booking.getClient().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Só quem contratou o serviço pode avaliá-lo");
        }
        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BusinessException("Só é possível avaliar uma ordem COMPLETED (status atual: "
                    + booking.getStatus() + ")");
        }
        if (reviewRepository.existsByBookingId(bookingId)) {
            throw new BusinessException("Esta ordem já foi avaliada");
        }

        Review review = new Review();
        review.setBooking(booking);
        review.setReviewer(booking.getClient());
        review.setRating(request.rating().shortValue());
        review.setComment(TextSanitizer.clean(request.comment()));
        return ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> findByService(Long serviceId, Pageable pageable) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResourceNotFoundException("Serviço", serviceId);
        }
        return reviewRepository.findByBooking_Service_Id(serviceId, pageable).map(ReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public ReviewResponse findById(Long id) {
        return ReviewResponse.from(reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avaliação", id)));
    }
}
