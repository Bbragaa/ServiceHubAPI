package com.servicehub.exception;

/** Violação de regra de negócio (ex.: cliente tentando cadastrar serviço). Mapeada para HTTP 409 (business-rule). */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
