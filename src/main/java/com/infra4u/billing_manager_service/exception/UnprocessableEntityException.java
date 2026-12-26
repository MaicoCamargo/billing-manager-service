package com.infra4u.billing_manager_service.exception;

import lombok.Getter;

@Getter
public class UnprocessableEntityException extends RuntimeException {

    /** Stable, machine readable reason; null when the failure has no specific code. */
    private final String code;

    public UnprocessableEntityException(String message) {
        this(null, message);
    }

    public UnprocessableEntityException(String code, String message) {
        super(message);
        this.code = code;
    }
}
