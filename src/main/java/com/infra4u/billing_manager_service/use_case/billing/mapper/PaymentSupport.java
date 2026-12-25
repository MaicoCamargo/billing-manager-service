package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.entity.PaymentStatus;
import com.infra4u.billing_manager_service.use_case.billing.model.response.LoadedStatus;
import com.infra4u.billing_manager_service.entity.PaymentType;
import com.infra4u.billing_manager_service.entity.Status;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Rules shared by the billing mappers (installment split, due date, initial statuses). */
final class PaymentSupport {

    private PaymentSupport() {
    }

    static PaymentType paymentType(Long id) {
        final Types type = Types.getById(id);
        return new PaymentType(type.name(), type.getId());
    }

    /** Value of installment {@code i} (1-based); the last one takes the rounding remainder. */
    static BigDecimal installmentValue(BigDecimal value, int count, int i) {
        // always 2 decimals: dividing "5" by 10 must not round to whole units
        final BigDecimal n = BigDecimal.valueOf(count);
        BigDecimal each = value.divide(n, 2, RoundingMode.HALF_UP);
        if (each.multiply(BigDecimal.valueOf(count - 1L)).compareTo(value) > 0) {
            each = value.divide(n, 2, RoundingMode.DOWN); // tiny values: rounding up would make the last one negative
        }
        return i == count ? value.subtract(each.multiply(BigDecimal.valueOf(count - 1L))) : each;
    }

    /** Editable only while the payment is still PENDING or IN_PROGRESS (or has no status yet). */
    static boolean isOpen(Payment payment) {
        final LoadedStatus current = payment.getPaymentStatuses() == null || payment.getPaymentStatuses().isEmpty()
                ? null : LoadedStatus.of(payment.getPaymentStatuses());
        return current == null
                || Statuses.PENDING.getId().equals(current.id())
                || Statuses.IN_PROGRESS.getId().equals(current.id());
    }

    /** Last second of the month that starts the billing cycle of installment {@code i} (1-based). */
    static LocalDateTime dueDate(int i) {
        return LocalDateTime.now().plusMonths(i - 1L).withDayOfMonth(1).with(TemporalAdjusters.firstDayOfNextMonth())
                .withHour(23).withMinute(59).withSecond(59);
    }

    static List<PaymentStatus> statuses(Types type, LocalDateTime expirationDate) {
        final List<PaymentStatus> statuses = new ArrayList<>();
        final Statuses base = expirationDate != null && expirationDate.isAfter(LocalDateTime.now())
                ? Statuses.IN_PROGRESS : Statuses.PENDING;
        statuses.add(new PaymentStatus(new Status(base.getId(), base.name())));
        if (type == Types.CASH_ON_DELIVERY || type == Types.DEBIT_CARD) {
            statuses.add(new PaymentStatus(new Status(Statuses.COMPLETED.getId(), Statuses.COMPLETED.name())));
        }
        return statuses;
    }
}
