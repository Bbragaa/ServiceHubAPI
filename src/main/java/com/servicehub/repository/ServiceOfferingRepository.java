package com.servicehub.repository;

import com.servicehub.model.ServiceCategory;
import com.servicehub.model.ServiceOffering;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, Long> {

    // @EntityGraph carrega o prestador junto, evitando N+1 ao montar o providerName
    @EntityGraph(attributePaths = "provider")
    Page<ServiceOffering> findByPriceBetween(BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable);

    @EntityGraph(attributePaths = "provider")
    Page<ServiceOffering> findByCategoryAndPriceBetween(ServiceCategory category, BigDecimal minPrice,
                                                        BigDecimal maxPrice, Pageable pageable);

    @EntityGraph(attributePaths = "provider")
    List<ServiceOffering> findByProviderIdAndActiveTrue(Long providerId);

    boolean existsByProviderId(Long providerId);

    boolean existsByIdAndProviderId(Long id, Long providerId);
}
