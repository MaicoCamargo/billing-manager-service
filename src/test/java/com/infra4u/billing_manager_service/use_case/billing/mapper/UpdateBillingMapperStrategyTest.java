package com.infra4u.billing_manager_service.use_case.billing.mapper;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.entity.PaymentStatus;
import com.infra4u.billing_manager_service.entity.Status;
import com.infra4u.billing_manager_service.exception.UnprocessableEntityException;
import com.infra4u.billing_manager_service.use_case.billing.BillingRepository;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.billing.model.request.SimpleBillingUpdate;
import com.infra4u.billing_manager_service.use_case.billing.model.request.SimplePayment;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UpdateBillingMapperStrategyTest {

    private final BillingRepository repository = mock(BillingRepository.class);
    private final UpdateBillingMapperStrategy mapper = new UpdateBillingMapperStrategy(repository);

    private Billing billingWith(Statuses status) {
        final Billing billing = new Billing();
        billing.setId(1L);
        billing.setName("old");
        final Payment payment = new Payment();
        payment.setValue(BigDecimal.TEN);
        payment.setPaymentStatuses(new ArrayList<>(List.of(new PaymentStatus(new Status(status.getId(), status.name())))));
        billing.setPayments(new ArrayList<>(List.of(payment)));
        when(repository.findById(1L)).thenReturn(Optional.of(billing));
        return billing;
    }

    private SimpleBillingUpdate update() {
        return new SimpleBillingUpdate("new", "d", new BigDecimal("20.00"), 1L, 1L, 1L,
                List.of(new SimplePayment(2, new BigDecimal("20.00"), null, Types.CREDIT_CARD)));
    }

    @Test
    @DisplayName("Open billing is replaced: new name, new amount, new payments")
    void editsOpenBilling() {
        billingWith(Statuses.PENDING);

        final Billing result = mapper.map(update());

        assertEquals("new", result.getName());
        assertEquals(new BigDecimal("20.00"), result.getAmount());
        assertEquals(2, result.getPayments().size());
    }

    @Test
    @DisplayName("Billing with a COMPLETED or CANCELED payment cannot be edited")
    void refusesNonOpenBilling() {
        for (Statuses status : new Statuses[]{Statuses.COMPLETED, Statuses.CANCELED}) {
            billingWith(status);
            assertThrows(UnprocessableEntityException.class, () -> mapper.map(update()));
        }
    }
}
