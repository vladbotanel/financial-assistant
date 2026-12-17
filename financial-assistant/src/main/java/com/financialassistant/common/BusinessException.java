package com.financialassistant.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Incalcare a unei reguli de business (fonduri insuficiente, duplicat, etc). */
@Getter
public class BusinessException extends RuntimeException {
    private final HttpStatus status;

    public BusinessException(String message) {
        this(HttpStatus.BAD_REQUEST, message);
    }

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, message);
    }
}
