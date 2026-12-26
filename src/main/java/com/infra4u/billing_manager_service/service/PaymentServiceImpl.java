package com.infra4u.billing_manager_service.service;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.entity.PaymentStatus;
import com.infra4u.billing_manager_service.entity.Status;
import com.infra4u.billing_manager_service.exception.NotFoundException;
import com.infra4u.billing_manager_service.exception.UnprocessableEntityException;
import com.infra4u.billing_manager_service.use_case.billing.BillingRepository;
import com.infra4u.billing_manager_service.use_case.billing.mapper.PaymentSupport;
import com.infra4u.billing_manager_service.use_case.billing.model.response.LoadedStatus;
import com.infra4u.billing_manager_service.use_case.payment.PaymentRepository;
import com.infra4u.billing_manager_service.use_case.payment.PaymentService;
import com.infra4u.billing_manager_service.use_case.payment.mapper.CreatePaymentMapper;
import com.infra4u.billing_manager_service.use_case.payment.mapper.LoadedPaymentMapper;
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
    private final BillingRepository billingRepository;
    private final CreatePaymentMapper createPaymentMapper;
    private final LoadedPaymentMapper loadedPaymentMapper;

    @Override
    @Transactional
    public LoadedPayment update(UpdatePayment data) {
        final Payment payment = paymentRepository.findByCode(data.code())
                .orElseThrow(() -> new NotFoundException("Payment not found"));

        final Statuses status = Statuses.getById(data.status().getId());
        payment.getPaymentStatuses().add(new PaymentStatus(new Status(status.getId(), status.name()), payment));
        if (Objects.nonNull(data.value())) {
            payment.setValue(data.value());
        }
        if (Objects.nonNull(data.type())) {
            payment.setPaymentType(PaymentSupport.paymentType(data.type().getId()));
        }

        // the new value is already applied to the managed payment, so the sum below includes it
        if (Objects.nonNull(data.value()) && Objects.nonNull(payment.getBilling())
                && total(payment.getBilling()).compareTo(payment.getBilling().getAmount()) > 0) {
            throw new UnprocessableEntityException("PAYMENT_EXCEEDS_BILLING_AMOUNT", EXCEEDS);
        }
        return loadedPaymentMapper.map(paymentRepository.save(payment));
    }

    @Override
    @Transactional
    public LoadedPayment create(CreatePayment data) {
        // row lock on the billing: two concurrent creates cannot both pass the limit check
        final Billing billing = billingRepository.findWithLockByCode(data.billing())
                .orElseThrow(() -> new NotFoundException("Billing not found"));
        if (total(billing).add(data.value()).compareTo(billing.getAmount()) > 0) {
            throw new UnprocessableEntityException("PAYMENT_EXCEEDS_BILLING_AMOUNT", EXCEEDS);
        }
        final Payment payment = createPaymentMapper.map(data);
        payment.setBilling(billing);
        // shortcut: free-code check is not atomic, the unique index is the backstop (a clash is a 500, odds ~1 in 2.7e10), upgrade if volume grows
        do {
            payment.setCode(Payment.newCode());
        } while (paymentRepository.existsByCode(payment.getCode()));
        final Payment saved = paymentRepository.save(payment);
        return loadedPaymentMapper.map(saved);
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
