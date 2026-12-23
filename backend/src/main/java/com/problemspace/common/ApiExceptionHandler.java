package com.problemspace.common;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns exceptions from any controller into JSON with an "errors" object, such as
 * {"username": "is already taken"}, so a form can show each message beside its field.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler
    ProblemDetail handleInvalidBody(MethodArgumentNotValidException e) {
        var errors = new LinkedHashMap<String, String>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return problem(HttpStatus.BAD_REQUEST, errors);
    }

    @ExceptionHandler
    ProblemDetail handleInvalidField(InvalidFieldException e) {
        return problem(e.getStatus(), Map.of(e.getField(), e.getMessage()));
    }

    private static ProblemDetail problem(HttpStatus status, Map<String, String> errors) {
        var problem = ProblemDetail.forStatus(status);
        problem.setProperty("errors", errors);
        return problem;
    }
}
