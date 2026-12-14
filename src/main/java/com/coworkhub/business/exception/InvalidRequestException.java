package com.coworkhub.business.exception;

import org.springframework.http.HttpStatus;

public class InvalidRequestException extends BusinessException {

    public InvalidRequestException(String codigo, String message) {
        super(HttpStatus.BAD_REQUEST, codigo, message);
    }
}
