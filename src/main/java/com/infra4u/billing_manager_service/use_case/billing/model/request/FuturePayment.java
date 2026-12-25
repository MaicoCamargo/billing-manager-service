package com.infra4u.billing_manager_service.use_case.billing.model.request;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record FuturePayment(@NotNull @Positive BigDecimal value, @NotNull @Positive Integer installments, @JsonFormat(shape = JsonFormat.Shape.STRING) @NotNull LocalDate expiresAt, Statuses status, @NotNull Types type) {
    public FuturePayment(BigDecimal value, Integer installments, LocalDate expiresAt, Types type) {
        this(value, installments, expiresAt, Statuses.PENDING, type);
    }
}
