package com.infra4u.billing_manager_service.service;

import com.infra4u.billing_manager_service.config.multi_tenant.TenantContext;
import com.infra4u.billing_manager_service.config.multi_tenant.TenantPropertySource;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.entity.PaymentStatus;
import com.infra4u.billing_manager_service.entity.Status;
import com.infra4u.billing_manager_service.use_case.payment.PaymentRepository;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentStatusScheduler {

    private final PaymentRepository paymentRepository;
    private final TenantPropertySource tenantPropertySource;
    private final PlatformTransactionManager transactionManager;

    @Scheduled(cron = "0 0 0 1 * ?")
    public void updatePendingPayments() {
        // one transaction per tenant, opened AFTER the tenant is set: the connection comes from that tenant's pool
        final TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tenantPropertySource.loadTenantProperties().keySet().forEach(tenant -> {
            try {
                TenantContext.setCurrentTenant(tenant);
                tx.executeWithoutResult(status -> completeDueCreditCardPayments());
            } finally {
                TenantContext.setCurrentTenant(null);
            }
        });
    }

    /** Credit card payments whose due date is today or earlier become COMPLETED. */
    private void completeDueCreditCardPayments() {
        final List<Payment> payments = paymentRepository
                .findPendingCreditCardPayments(LocalDate.now().atTime(23, 59, 59));
        for (Payment payment : payments) {
            payment.getPaymentStatuses()
                    .add(new PaymentStatus(new Status(Statuses.COMPLETED.getId()), payment));
        }
        paymentRepository.saveAll(payments);
    }
}
