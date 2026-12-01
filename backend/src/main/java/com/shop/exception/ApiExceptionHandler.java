package com.shop.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maps every error to an RFC 7807 ProblemDetail with a stable `code` and optional `fieldErrors`. */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail notFound(ResourceNotFoundException ex) {
        return ApiProblems.of(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException ex) {
        return ApiProblems.of(HttpStatus.CONFLICT, ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(InsufficientStockException.class)
    ProblemDetail insufficientStock(InsufficientStockException ex) {
        ProblemDetail pd = ApiProblems.of(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", ex.getMessage());
        pd.setProperty("productId", ex.getProductId());
        pd.setProperty("available", ex.getAvailable());
        pd.setProperty("requested", ex.getRequested());
        return pd;
    }

    @ExceptionHandler(InvalidOrderTransitionException.class)
    ProblemDetail invalidTransition(InvalidOrderTransitionException ex) {
        ProblemDetail pd = ApiProblems.of(HttpStatus.CONFLICT, "INVALID_ORDER_TRANSITION", ex.getMessage());
        pd.setProperty("from", ex.getFrom());
        pd.setProperty("to", ex.getTo());
        pd.setProperty("allowed", ex.getAllowed());
        return pd;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail illegalArgument(IllegalArgumentException ex) {
        return ApiProblems.of(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail typeMismatch(MethodArgumentTypeMismatchException ex) {
        return ApiProblems.of(HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                "Invalid value for parameter '" + ex.getName() + "'");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail constraintViolation(ConstraintViolationException ex) {
        ProblemDetail pd = ApiProblems.of(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed");
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> v : ex.getConstraintViolations()) {
            errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage());
        }
        pd.setProperty("fieldErrors", errors);
        return pd;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail dataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return ApiProblems.of(HttpStatus.CONFLICT, "DATA_INTEGRITY",
                "The operation conflicts with existing data (duplicate or referenced record)");
    }

    /** SQLite constraint failures (FK/unique/check) often surface as JpaSystemException rather than DataIntegrityViolation. */
    @ExceptionHandler(JpaSystemException.class)
    ProblemDetail jpaSystem(JpaSystemException ex) {
        String msg = String.valueOf(ex.getMostSpecificCause().getMessage());
        if (msg.contains("CONSTRAINT")) {
            log.warn("SQLite constraint violation: {}", msg);
            return ApiProblems.of(HttpStatus.CONFLICT, "DATA_INTEGRITY",
                    "The operation conflicts with existing data (duplicate or referenced record)");
        }
        return unexpected(ex);
    }

    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials(BadCredentialsException ex) {
        return ApiProblems.of(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
    }

    @ExceptionHandler(DisabledException.class)
    ProblemDetail disabled(DisabledException ex) {
        return ApiProblems.of(HttpStatus.FORBIDDEN, "ACCOUNT_BLOCKED", "This account is blocked");
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail authentication(AuthenticationException ex) {
        return ApiProblems.of(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accessDenied(AccessDeniedException ex) {
        return ApiProblems.of(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return ApiProblems.of(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected server error");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail pd = ApiProblems.of(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed");
        Map<String, List<String>> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                errors.computeIfAbsent(fe.getField(), k -> new java.util.ArrayList<>()).add(fe.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors().forEach(ge ->
                errors.computeIfAbsent(ge.getObjectName(), k -> new java.util.ArrayList<>()).add(ge.getDefaultMessage()));
        pd.setProperty("fieldErrors", errors);
        return ResponseEntity.badRequest().body(pd);
    }

    /** Ensure framework-generated problems (404, 405, bad JSON...) also carry a `code`. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail pd && (pd.getProperties() == null || !pd.getProperties().containsKey("code"))) {
            String code = statusCode instanceof HttpStatus hs ? hs.name() : "ERROR_" + statusCode.value();
            if (ex instanceof org.springframework.http.converter.HttpMessageNotReadableException) {
                code = "MALFORMED_REQUEST";
            }
            pd.setProperty("code", code);
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }
}
