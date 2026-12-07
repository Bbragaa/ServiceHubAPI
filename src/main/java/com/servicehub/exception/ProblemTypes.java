package com.servicehub.exception;

import java.net.URI;

/** Valores do campo "type" dos erros ProblemDetail (RFC 9457), conforme a tabela de status codes do Mapa. */
public final class ProblemTypes {

    private static final String PREFIX = "urn:servicehub:problem:";

    public static final URI VALIDATION_ERROR = URI.create(PREFIX + "validation-error");
    public static final URI UNAUTHORIZED = URI.create(PREFIX + "unauthorized");
    public static final URI FORBIDDEN = URI.create(PREFIX + "forbidden");
    public static final URI NOT_FOUND = URI.create(PREFIX + "not-found");
    public static final URI EMAIL_ALREADY_EXISTS = URI.create(PREFIX + "email-already-exists");
    public static final URI BUSINESS_RULE = URI.create(PREFIX + "business-rule");
    public static final URI INVALID_TRANSITION = URI.create(PREFIX + "invalid-transition");
    public static final URI METHOD_NOT_ALLOWED = URI.create(PREFIX + "method-not-allowed");
    public static final URI UNSUPPORTED_MEDIA_TYPE = URI.create(PREFIX + "unsupported-media-type");
    public static final URI INTERNAL_ERROR = URI.create(PREFIX + "internal-error");

    private ProblemTypes() {
    }
}
