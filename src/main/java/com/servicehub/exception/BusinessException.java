package com.servicehub.exception;

/** Violação de regra de negócio (ex.: cliente tentando cadastrar serviço). Mapeada para HTTP 422. */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
