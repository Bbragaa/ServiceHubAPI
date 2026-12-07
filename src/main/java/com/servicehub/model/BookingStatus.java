package com.servicehub.model;

import java.util.Map;
import java.util.Set;

/**
 * Status da ordem de serviço e a máquina de estados da seção 4 do Mapa.
 * COMPLETED e CANCELLED são terminais.
 */
public enum BookingStatus {
    PENDING,
    ACCEPTED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED;

    private static final Map<BookingStatus, Set<BookingStatus>> TRANSITIONS = Map.of(
            PENDING, Set.of(ACCEPTED, CANCELLED),
            ACCEPTED, Set.of(IN_PROGRESS, CANCELLED),
            IN_PROGRESS, Set.of(COMPLETED),
            COMPLETED, Set.of(),
            CANCELLED, Set.of());

    public boolean canTransitionTo(BookingStatus target) {
        return TRANSITIONS.get(this).contains(target);
    }

    /** Ordens nestes status bloqueiam a exclusão do serviço ou do usuário (RN10). */
    public boolean isActive() {
        return this == PENDING || this == ACCEPTED || this == IN_PROGRESS;
    }
}
