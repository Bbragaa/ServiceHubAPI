package com.servicehub.repository;

import com.servicehub.model.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByBookingId(Long bookingId);

    @Override
    @EntityGraph(attributePaths = {"booking", "booking.service", "reviewer"})
    Optional<Review> findById(Long id);

    @EntityGraph(attributePaths = {"booking", "booking.service", "reviewer"})
    Page<Review> findByBooking_Service_Id(Long serviceId, Pageable pageable);
}
