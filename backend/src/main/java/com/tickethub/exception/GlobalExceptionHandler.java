package com.tickethub.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.dao.OptimisticLockingFailureException;
import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleStatus(ResponseStatusException e, HttpServletRequest request) {
        int status = e.getStatusCode().value();
        if (status == 403) {
            log.warn("Access denied: {} {} - {}", request.getMethod(), request.getRequestURI(), e.getReason());
        }
        return build(status, e.getReason(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException e, HttpServletRequest request) {
        log.warn("Access denied: {} {}", request.getMethod(), request.getRequestURI());
        return build(403, "Access denied", request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e, HttpServletRequest request) {
        var error = e.getBindingResult().getFieldErrors().get(0);
        return build(400, error.getField() + ": " + error.getDefaultMessage(), request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,PropertyReferenceException.class})
    public ResponseEntity<ApiError> handleBadRequest(Exception e, HttpServletRequest request) {
        return build(400, "Invalid request", request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleConflict(OptimisticLockingFailureException e, HttpServletRequest request) {
        return build(409, "This ticket was changed by someone else, please reload it", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception e, HttpServletRequest request) {
        if (e instanceof ErrorResponse springError) {
            return build(springError.getStatusCode().value(), e.getMessage(), request);
        }
        log.error("Unexpected error on {}", request.getRequestURI(), e);
        return build(500, "Internal server error", request);
    }

    private ResponseEntity<ApiError> build(int status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiError(status, message, request.getRequestURI()));
    }
}
