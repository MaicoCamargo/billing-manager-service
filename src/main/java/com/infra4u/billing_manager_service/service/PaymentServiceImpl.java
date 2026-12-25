package com.infra4u.billing_manager_service.service;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.exception.NotFoundException;
import com.infra4u.billing_manager_service.exception.UnprocessableEntityException;
import com.infra4u.billing_manager_service.use_case.billing.BillingRepository;
import com.infra4u.billing_manager_service.use_case.billing.model.response.LoadedStatus;
import com.infra4u.billing_manager_service.use_case.payment.PaymentRepository;
import com.infra4u.billing_manager_service.use_case.payment.PaymentService;
import com.infra4u.billing_manager_service.use_case.payment.mapper.CreatePaymentMapperStrategy;
import com.infra4u.billing_manager_service.use_case.payment.mapper.LoadedPaymentMapperStrategy;
import com.infra4u.billing_manager_service.use_case.payment.mapper.UpdatePaymentMapperStrategy;
import com.infra4u.billing_manager_service.use_case.payment.model.request.CreatePayment;
import com.infra4u.billing_manager_service.use_case.payment.model.request.UpdatePayment;
import com.infra4u.billing_manager_service.use_case.payment.model.response.LoadedPayment;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final String EXCEEDS = "Total amount exceeds billing amount";

    private final PaymentRepository paymentRepository;
    private final UpdatePaymentMapperStrategy updatePaymentMapperStrategy;
    private final BillingRepository billingRepository;
    private final CreatePaymentMapperStrategy createPaymentMapperStrategy;
    private final LoadedPaymentMapperStrategy loadedPaymentMapperStrategy;

    @Override
    @Transactional
    public LoadedPayment update(UpdatePayment data) {
        final Payment payment = this.updatePaymentMapperStrategy.map(data);
        // the mapper has already applied the new value/status to the managed payment, so the sum below includes it
        if (Objects.nonNull(data.value()) && Objects.nonNull(payment.getBilling())
                && total(payment.getBilling()).compareTo(payment.getBilling().getAmount()) > 0) {
            throw new UnprocessableEntityException(EXCEEDS);
        }
        return loadedPaymentMapperStrategy.map(paymentRepository.save(payment));
    }

    @Override
    @Transactional
    public LoadedPayment create(CreatePayment data) {
        // row lock on the billing: two concurrent creates cannot both pass the limit check
        final Billing billing = billingRepository.findWithLockById(data.billing())
                .orElseThrow(() -> new NotFoundException("Billing not found"));
        if (total(billing).add(data.value()).compareTo(billing.getAmount()) > 0) {
            throw new UnprocessableEntityException(EXCEEDS);
        }
        final Payment saved = paymentRepository.save(createPaymentMapperStrategy.map(data));
        return loadedPaymentMapperStrategy.map(saved);
    }

    /** Sum of the billing payments that are not canceled. */
    private static BigDecimal total(Billing billing) {
        return billing.getPayments().stream()
                .filter(p -> {
                    final LoadedStatus current = p.getPaymentStatuses() == null ? null : LoadedStatus.of(p.getPaymentStatuses());
                    return current == null || !Statuses.CANCELED.getId().equals(current.id());
                })
                .map(Payment::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
