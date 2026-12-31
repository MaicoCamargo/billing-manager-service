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
        return new LoadedBilling( billing.getName(), billing.getDescription(), billing.getAmount(), billing.getOrderId(), payments, billing.getCode(), billing.getCreatedAt());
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
