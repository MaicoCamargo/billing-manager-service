package com.infra4u.billing_manager_service.model.http.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorMessage(String message, String description, String code) {

    public ErrorMessage(String message, String description) {
        this(message, description, null);
    }
}
