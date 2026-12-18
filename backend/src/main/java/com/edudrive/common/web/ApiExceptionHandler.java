package com.edudrive.common.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.stream.Collectors;

/**
 * Component of the common module. This type keeps its responsibility within the package layer indicated by its location.
 */
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException error){return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,error.getMessage());}
    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail conflict(IllegalStateException error){return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,error.getMessage());}
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail duplicate(DataIntegrityViolationException error){return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"La ressource existe déjà ou ne respecte pas les contraintes de données.");}
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException error){
        String detail=error.getBindingResult().getFieldErrors().stream().map(e->e.getField()+": "+e.getDefaultMessage()).collect(Collectors.joining("; "));
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,detail);
    }
}
