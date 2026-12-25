package com.infra4u.billing_manager_service.use_case.billing.model.request;

import jakarta.validation.constraints.*;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;

import java.math.BigDecimal;

public record PaidBilling(
        String name,
        String description,
        @NotNull Types type,
        @NotNull @Positive BigDecimal amount,
        String order,
        @NotNull Long user,
        @NotNull Long service) {
}
