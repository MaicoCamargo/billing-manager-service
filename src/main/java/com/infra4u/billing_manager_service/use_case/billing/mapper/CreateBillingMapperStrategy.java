package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.use_case.billing.BillingMapperStrategy;
import com.infra4u.billing_manager_service.use_case.billing.model.request.CreateBilling;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static com.infra4u.billing_manager_service.use_case.billing.mapper.PaymentSupport.installmentValue;
import static com.infra4u.billing_manager_service.use_case.billing.mapper.PaymentSupport.paymentType;

@Component
public class CreateBillingMapperStrategy implements BillingMapperStrategy<Billing, CreateBilling> {
    @Override
    public Billing map(CreateBilling billing) {
        final List<Payment> payments = new ArrayList<>();
        billing.futurePayments().forEach(payment -> {
            for (int i = 1; i <= payment.installments(); i++) {
                payments.add(new Payment(installmentValue(payment.value(), payment.installments(), i), i,
                        paymentType(payment.type().getId()), payment.expiresAt().atTime(LocalTime.MAX)));
            }
        });

        // todo verificar se valor dos pagamentos nao é maior que billing.amount caso sim retornar erro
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
