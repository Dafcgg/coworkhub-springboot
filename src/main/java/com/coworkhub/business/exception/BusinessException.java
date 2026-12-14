package com.coworkhub.business.exception;

import org.springframework.http.HttpStatus;

/**
 * Excepción base de la capa de negocio con código de regla/error y estado HTTP asociado.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public BusinessException(HttpStatus status, String codigo, String message) {
        super(message);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCodigo() {
        return codigo;
    }
}
