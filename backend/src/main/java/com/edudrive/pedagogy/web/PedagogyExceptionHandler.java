// pedagogy/web/PedagogyExceptionHandler.java
package com.edudrive.pedagogy.web;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.pedagogy.application.service.PedagogyException;
import com.edudrive.security.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(basePackages = {"com.edudrive.pedagogy.web", "com.edudrive.exams.web"})
public class PedagogyExceptionHandler {
    @ExceptionHandler(PedagogyException.class)
    ResponseEntity<ApiError> pedagogy(PedagogyException e) {
        HttpStatus status = switch (e.getType()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case CONFLICT -> HttpStatus.CONFLICT;
        };
        return error(status, e.getType().name(), e.getMessage());
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> api(ApiException e) {
        HttpStatus status = switch (e.getKind()) {
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
        return error(status, e.getCode(), e.getMessage());
    }

        @ExceptionHandler(BookingException.class)
    ResponseEntity<ApiError> booking(BookingException e) {
        HttpStatus status = switch (e.getKind()) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT, INSUFFICIENT_BALANCE -> HttpStatus.CONFLICT;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return error(status, e.getCode(), e.getMessage());
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ResponseEntity<ApiError> invalid(Exception e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Données invalides.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> conflict(DataIntegrityViolationException e) {
        return error(HttpStatus.CONFLICT, "CONFLICT", "Donnée déjà enregistrée ou incohérente.");
    }

    private static ResponseEntity<ApiError> error(HttpStatus s, String code, String message) {
        return ResponseEntity.status(s).body(ApiError.of(code, message));
    }
}