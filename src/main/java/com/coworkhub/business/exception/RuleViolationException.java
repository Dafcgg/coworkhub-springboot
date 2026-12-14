package com.coworkhub.business.exception;

import org.springframework.http.HttpStatus;

public class RuleViolationException extends BusinessException {

    public RuleViolationException(String codigo, String message) {
        super(HttpStatus.CONFLICT, codigo, message);
    }
}
