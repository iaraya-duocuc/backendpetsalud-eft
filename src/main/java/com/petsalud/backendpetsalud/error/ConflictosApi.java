package com.petsalud.backendpetsalud.error;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ConflictosApi {

    @ExceptionHandler(ConflictoOperacion.class)
    public ProblemDetail responder(ConflictoOperacion conflicto) {
        return conflicto.getBody();
    }
}
