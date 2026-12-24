package com.infra4u.billing_manager_service.use_case.billing.model.request;

import jakarta.validation.constraints.*;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;

import java.math.BigDecimal;

public record SimplePayment(@NotNull @Positive Integer installments,
                            @NotNull @Positive BigDecimal value,
                            Statuses status,
                            @NotNull Types type) {
}
