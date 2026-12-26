package com.infra4u.billing_manager_service.use_case.billing.model.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One installment; {@code code} is what PUT /payments takes. */
public record LoadedInstallment(
        String code,
        Integer installment,
        BigDecimal value,
        LocalDateTime expirationDate,
        LoadedStatus status) {
}
