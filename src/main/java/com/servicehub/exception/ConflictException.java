package com.servicehub.exception;

/** Conflito com o estado atual do recurso (ex.: e-mail já cadastrado). Mapeada para HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
