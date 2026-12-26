package com.infra4u.billing_manager_service.use_case.payment.model.request;

import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record UpdatePayment(
        @NotBlank String code,
        @NotNull Statuses status,
        @Positive BigDecimal value,
        Types type) {
}
