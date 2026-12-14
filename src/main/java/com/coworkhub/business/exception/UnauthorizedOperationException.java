package com.coworkhub.business.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedOperationException extends BusinessException {

    public UnauthorizedOperationException(String message) {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }
}
