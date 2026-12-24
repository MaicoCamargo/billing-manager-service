package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.use_case.billing.BillingMapperStrategy;
import com.infra4u.billing_manager_service.use_case.billing.model.request.SimpleBilling;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static com.infra4u.billing_manager_service.use_case.billing.mapper.PaymentSupport.*;

@Component
public class SimpleBillingMapperStrategy implements BillingMapperStrategy<Billing, SimpleBilling> {

    @Override
    public Billing map(SimpleBilling billing) {
        final List<Payment> payments = new ArrayList<>();
        billing.payments().forEach(payment -> {
            for (int i = 1; i <= payment.installments(); i++) {
                final LocalDateTime due = dueDate(i);
                payments.add(new Payment(installmentValue(payment.value(), payment.installments(), i), i,
                        paymentType(payment.type().getId()), due, statuses(payment.type(), due)));
            }
        });

        return new Billing(
                billing.name(),
                billing.description(),
                billing.amount(),
                payments.size(),
                billing.order(),
                billing.service(),
                billing.user(),
                payments
        );
    }
}
