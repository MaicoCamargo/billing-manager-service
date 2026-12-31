package com.infra4u.billing_manager_service.use_case.billing.model.response;

import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;

public record LoadedBilling(String name, String description, BigDecimal amount, String order, Collection<LoadedPaymentSummary> payments, Statuses status, String code, LocalDateTime createdAt) {
}
