package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.PaymentStatus;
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
        final BigDecimal each = value.divide(BigDecimal.valueOf(count), RoundingMode.HALF_UP);
        return i == count ? value.subtract(each.multiply(BigDecimal.valueOf(count - 1L))) : each;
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
