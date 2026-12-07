package com.servicehub.repository;

import com.servicehub.model.Booking;
import com.servicehub.model.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Override
    @EntityGraph(attributePaths = {"service", "service.provider", "client"})
    Optional<Booking> findById(Long id);

    /** Visão do ADMIN: todas as ordens, opcionalmente filtradas por status. */
    @EntityGraph(attributePaths = {"service", "service.provider", "client"})
    @Query("select b from Booking b where (:status is null or b.status = :status)")
    Page<Booking> findAllByStatus(@Param("status") BookingStatus status, Pageable pageable);

    /** RN13: só as ordens em que o usuário participa, como cliente e/ou como prestador do serviço. */
    @EntityGraph(attributePaths = {"service", "service.provider", "client"})
    @Query("""
            select b from Booking b
            where (:status is null or b.status = :status)
              and ((:asClient = true and b.client.id = :userId)
                or (:asProvider = true and b.service.provider.id = :userId))
            """)
    Page<Booking> findByParticipant(@Param("userId") Long userId, @Param("asClient") boolean asClient,
                                    @Param("asProvider") boolean asProvider, @Param("status") BookingStatus status,
                                    Pageable pageable);
}
