package com.petsalud.backendpetsalud.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class ConflictoOperacion extends ErrorResponseException {

    public ConflictoOperacion(String codigo, String titulo, String detalle) {
        super(HttpStatus.CONFLICT, problema(codigo, titulo, detalle), null);
    }

    private static ProblemDetail problema(String codigo, String titulo, String detalle) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detalle);
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        return problema;
    }
}
