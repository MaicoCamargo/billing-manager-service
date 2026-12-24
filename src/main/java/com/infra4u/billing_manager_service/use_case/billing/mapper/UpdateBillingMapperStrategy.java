package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.exception.NotFoundException;
import com.infra4u.billing_manager_service.use_case.billing.BillingMapperStrategy;
import com.infra4u.billing_manager_service.use_case.billing.BillingRepository;
import com.infra4u.billing_manager_service.use_case.billing.model.request.SimpleBillingUpdate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static com.infra4u.billing_manager_service.use_case.billing.mapper.PaymentSupport.*;

@Component
@RequiredArgsConstructor
public class UpdateBillingMapperStrategy implements BillingMapperStrategy<Billing, SimpleBillingUpdate> {

    private final BillingRepository repository;

    @Override
    public Billing map(SimpleBillingUpdate data) {
        final Billing billing = repository.findById(data.id())
                .orElseThrow(() -> new NotFoundException("Billing not found"));
        final List<Payment> payments = new ArrayList<>();
        data.payments().forEach(payment -> {
            for (int i = 1; i <= payment.installments(); i++) {
                final LocalDateTime due = dueDate(i);
                payments.add(new Payment(billing.getId(), installmentValue(payment.value(), payment.installments(), i), i,
                        paymentType(payment.type().getId()), due, statuses(payment.type(), due)));
            }
        });
        billing.setName(billing.getName() + "::" + data.name());
        billing.setDescription(data.description());
        billing.setUserId(data.user());
        billing.getPayments().clear();
        billing.getPayments().addAll(payments);
        billing.setInstallmentCount(payments.size());
        return billing;
    }
}
