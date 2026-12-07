package com.servicehub.exception;

/** Parâmetro de consulta com valor fora do permitido (ex.: ?role=outro). Mapeada para HTTP 400. */
public class InvalidParameterException extends RuntimeException {

    private final String parameter;

    public InvalidParameterException(String parameter, String message) {
        super(message);
        this.parameter = parameter;
    }

    public String getParameter() {
        return parameter;
    }
}
