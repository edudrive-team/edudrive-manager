package com.edudrive.booking.web;

import com.edudrive.booking.domain.model.BookingException;
import java.util.*;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(basePackages = {"com.edudrive.booking.web", "com.edudrive.planning.web"})
public class BookingExceptionHandler {
  public record ApiError(String code, String message, Map<String, String> fields) {}

  @ExceptionHandler(BookingException.class)
  public ResponseEntity<ApiError> business(BookingException e) {
    HttpStatus status =
        switch (e.getKind()) {
          case INVALID -> HttpStatus.BAD_REQUEST;
          case NOT_FOUND -> HttpStatus.NOT_FOUND;
          case CONFLICT -> HttpStatus.CONFLICT;
          case FORBIDDEN -> HttpStatus.FORBIDDEN;
          case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
          case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
          case INSUFFICIENT_BALANCE -> HttpStatus.UNPROCESSABLE_ENTITY;
        };
    return ResponseEntity.status(status).body(new ApiError(e.getCode(), e.getMessage(), Map.of()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
    Map<String, String> fields = new LinkedHashMap<>();
    e.getBindingResult()
        .getFieldErrors()
        .forEach(f -> fields.put(f.getField(), f.getDefaultMessage()));
    return ResponseEntity.badRequest()
        .body(new ApiError("INVALID_REQUEST", "Données invalides.", fields));
  }

  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MissingRequestHeaderException.class,
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class,
    IllegalArgumentException.class
  })
  public ResponseEntity<ApiError> malformed(Exception e) {
    return ResponseEntity.badRequest()
        .body(
            new ApiError(
                "INVALID_REQUEST",
                "Vérifier le JSON, les paramètres, les UUID, les dates et Idempotency-Key.",
                Map.of()));
  }

  @ExceptionHandler({
    DataIntegrityViolationException.class,
    OptimisticLockingFailureException.class,
    PessimisticLockingFailureException.class
  })
  public ResponseEntity<ApiError> conflict(Exception e) {
    // Ne pas exposer la requête SQL, les identifiants ou les détails du pilote au client.
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            new ApiError(
                "PERSISTENCE_CONFLICT",
                "Une réservation concurrente ou une contrainte de cohérence empêche cette"
                    + " opération.",
                Map.of()));
  }
}
