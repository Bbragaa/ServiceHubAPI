package com.servicehub.exception;

import com.servicehub.model.BookingStatus;

/** Transição de status fora da máquina de estados (RN08). Mapeada para HTTP 409 (invalid-transition). */
public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(BookingStatus from, BookingStatus to) {
        super("Não é possível mudar de " + from + " para " + to + ".");
    }
}
