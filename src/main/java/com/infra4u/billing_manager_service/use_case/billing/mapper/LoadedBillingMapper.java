package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.use_case.billing.model.response.*;
import org.springframework.stereotype.Component;

import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class LoadedBillingMapper {

    public LoadedBilling map(Billing billing) {
        List<LoadedPaymentSummary> payments = billing.getPayments().stream()
                .collect(Collectors.groupingBy(payment -> payment.getPaymentType().getId()))
                .values().stream()
                .map(paymentList -> {
                    Payment last = paymentList.getLast();
                    BigDecimal totalValue = paymentList.stream()
                            .map(Payment::getValue)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    return new LoadedPaymentSummary(
                            totalValue,
                            last.getInstallment(),
                            new LoadedType(last.getPaymentType().getName(), last.getPaymentType().getId()),
                            last.getExpirationDate(),
                            groupStatus(paymentList),
                            installments(paymentList)
                    );
                })
                .toList();
        return new LoadedBilling( billing.getName(), billing.getDescription(), billing.getAmount(), billing.getOrderId(), payments, status(billing), billing.getCode(), billing.getCreatedAt());
    }

    /**
     * Billing status. The same rule is written as a query in {@code BillingRepository.findByLoadBillingQueryParams}
     * so the status filter works before paging: keep the two in step (StatusFilterIntegrationTest compares them).
     */
    static Statuses status(Billing billing) {
        final List<Payment> payments = billing.getPayments();
        if (Objects.isNull(payments) || payments.isEmpty()) {
            return Statuses.PENDING;
        }
        final BigDecimal total = payments.stream().map(Payment::getValue).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (Objects.nonNull(billing.getAmount()) && total.compareTo(billing.getAmount()) < 0) {
            return Statuses.PENDING;
        }
        final List<Long> current = payments.stream()
                .map(p -> p.getPaymentStatuses() == null ? null : LoadedStatus.of(p.getPaymentStatuses()))
                .map(s -> s == null ? null : s.id())
                .toList();
        if (current.stream().allMatch(Statuses.COMPLETED.getId()::equals)) {
            return Statuses.COMPLETED;
        }
        if (current.stream().allMatch(Statuses.CANCELED.getId()::equals)) {
            return Statuses.CANCELED;
        }
        if (current.stream().anyMatch(Statuses.LATE.getId()::equals)) {
            return Statuses.LATE;
        }
        return Statuses.IN_PROGRESS;
    }

    private static List<LoadedInstallment> installments(List<Payment> group) {
        return group.stream()
                .sorted(Comparator.comparing(Payment::getInstallment, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(p -> new LoadedInstallment(p.getCode(), p.getInstallment(), p.getValue(), p.getExpirationDate(),
                        LoadedStatus.of(p.getPaymentStatuses())))
                .toList();
    }

    /** The group is only COMPLETED when every installment is; otherwise show the latest unfinished status. */
    private static LoadedStatus groupStatus(List<Payment> group) {
        final List<LoadedStatus> current = group.stream()
                .map(p -> LoadedStatus.of(p.getPaymentStatuses()))
                .filter(Objects::nonNull)
                .toList();
        final Comparator<LoadedStatus> byDate = Comparator.comparing(LoadedStatus::date);
        return current.stream()
                .filter(s -> !Statuses.COMPLETED.getId().equals(s.id()))
                .max(byDate)
                .orElseGet(() -> current.stream().max(byDate).orElse(null));
    }
}
