package com.servicehub.exception;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Converte toda exceção em ProblemDetail (RFC 9457), servido como application/problem+json,
 * com type, title, status, detail, instance e timestamp. Erros de validação trazem também a lista errors.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, ProblemTypes.NOT_FOUND, "Recurso não encontrado", ex.getMessage(), request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ProblemDetail> handleConflict(ConflictException ex, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, ProblemTypes.EMAIL_ALREADY_EXISTS, "E-mail já cadastrado", ex.getMessage(),
                request);
    }

    @ExceptionHandler(InvalidStateTransitionException.class)
    public ResponseEntity<ProblemDetail> handleInvalidTransition(InvalidStateTransitionException ex,
                                                                 HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, ProblemTypes.INVALID_TRANSITION, "Transição de status inválida",
                ex.getMessage(), request);
    }

    /** Garante o 409 mesmo se duas requisições simultâneas passarem pela checagem de e-mail duplicado. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrity(DataIntegrityViolationException ex,
                                                             HttpServletRequest request) {
        log.warn("Violação de integridade: {}", ex.getMostSpecificCause().getMessage());
        return problem(HttpStatus.CONFLICT, ProblemTypes.BUSINESS_RULE, "Regra de negócio violada",
                "A operação viola uma restrição do banco de dados (ex.: registro duplicado)", request);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ProblemDetail> handleBusiness(BusinessException ex, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, ProblemTypes.BUSINESS_RULE, "Regra de negócio violada", ex.getMessage(),
                request);
    }

    /** Credenciais erradas no login ou usuário inativo. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, ProblemTypes.UNAUTHORIZED, "Não autenticado",
                "E-mail ou senha inválidos, ou usuário inativo", request);
    }

    /** Negado por @PreAuthorize ou por regra de dono no service. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, ProblemTypes.FORBIDDEN, "Acesso negado",
                "Seu perfil não tem permissão para esta operação", request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex,
                                                          HttpServletRequest request) {
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField))
                .map(error -> fieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        return validationProblem("Um ou mais campos estão inválidos.", errors, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleNotReadable(HttpMessageNotReadableException ex,
                                                          HttpServletRequest request) {
        List<Map<String, String>> errors = List.of();
        if (ex.getCause() instanceof InvalidFormatException ife && !ife.getPath().isEmpty()) {
            String field = ife.getPath().getLast().getFieldName();
            String message = "valor '" + ife.getValue() + "' inválido";
            if (ife.getTargetType().isEnum()) {
                message += ". Valores aceitos: " + Arrays.toString(ife.getTargetType().getEnumConstants());
            }
            errors = List.of(fieldError(field, message));
        }
        return validationProblem("Corpo da requisição ausente, malformado ou com valor inválido.", errors, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                           HttpServletRequest request) {
        String expected = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "desconhecido";
        String message = "valor '" + ex.getValue() + "' inválido, tipo esperado " + expected;
        if (ex.getRequiredType() != null && ex.getRequiredType().isEnum()) {
            message += ". Valores aceitos: " + Arrays.toString(ex.getRequiredType().getEnumConstants());
        }
        return validationProblem("Parâmetro com formato inválido.", List.of(fieldError(ex.getName(), message)),
                request);
    }

    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ProblemDetail> handleInvalidParameter(InvalidParameterException ex,
                                                                HttpServletRequest request) {
        return validationProblem("Parâmetro com valor inválido.",
                List.of(fieldError(ex.getParameter(), ex.getMessage())), request);
    }

    /** Ex.: ?sort=campoInexistente */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ProblemDetail> handlePropertyReference(PropertyReferenceException ex,
                                                                 HttpServletRequest request) {
        return validationProblem("Parâmetro de ordenação inválido.", List.of(fieldError("sort", ex.getMessage())),
                request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, ProblemTypes.NOT_FOUND, "Recurso não encontrado", "Rota não encontrada",
                request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                  HttpServletRequest request) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, ProblemTypes.METHOD_NOT_ALLOWED, "Método não permitido",
                "O método " + ex.getMethod() + " não é suportado nesta rota", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMediaType(HttpMediaTypeNotSupportedException ex,
                                                         HttpServletRequest request) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ProblemTypes.UNSUPPORTED_MEDIA_TYPE,
                "Content-Type não suportado", "Content-Type não suportado; use application/json", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(Exception ex, HttpServletRequest request) {
        log.error("Erro inesperado em {} {}", request.getMethod(), request.getRequestURI(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, ProblemTypes.INTERNAL_ERROR, "Erro interno",
                "Erro interno inesperado. Tente novamente mais tarde", request);
    }

    /** Monta o ProblemDetail padrão da API. Também usado pelos handlers de 401/403 do Spring Security. */
    public static ProblemDetail build(HttpStatus status, URI type, String title, String detail, String instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(type);
        problem.setTitle(title);
        problem.setInstance(URI.create(instance));
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    private static ResponseEntity<ProblemDetail> validationProblem(String detail, List<Map<String, String>> errors,
                                                                   HttpServletRequest request) {
        ProblemDetail problem = build(HttpStatus.BAD_REQUEST, ProblemTypes.VALIDATION_ERROR, "Dados inválidos", detail,
                request.getRequestURI());
        problem.setProperty("errors", errors);
        return respond(problem);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, URI type, String title, String detail,
                                                         HttpServletRequest request) {
        return respond(build(status, type, title, detail, request.getRequestURI()));
    }

    private static ResponseEntity<ProblemDetail> respond(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private static Map<String, String> fieldError(String field, String message) {
        return Map.of("field", field == null ? "" : field, "message", message == null ? "inválido" : message);
    }
}
