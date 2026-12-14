package com.coworkhub.business.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenOperationException extends BusinessException {

    public ForbiddenOperationException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public ForbiddenOperationException(String codigo, String message) {
        super(HttpStatus.FORBIDDEN, codigo, message);
    }
}
