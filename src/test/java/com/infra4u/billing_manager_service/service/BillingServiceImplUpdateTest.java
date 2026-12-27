package com.infra4u.billing_manager_service.service;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.entity.PaymentStatus;
import com.infra4u.billing_manager_service.entity.Status;
import com.infra4u.billing_manager_service.exception.UnprocessableEntityException;
import com.infra4u.billing_manager_service.use_case.billing.BillingRepository;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.billing.mapper.LoadedBillingMapper;
import com.infra4u.billing_manager_service.use_case.billing.mapper.SimpleBillingMapper;
import com.infra4u.billing_manager_service.use_case.billing.model.request.SimpleBilling;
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

class BillingServiceImplUpdateTest {

    private final BillingRepository repository = mock(BillingRepository.class);
    private final LoadedBillingMapper loaded = mock(LoadedBillingMapper.class);
    private final BillingServiceImpl service = new BillingServiceImpl(repository, loaded, null, null, new SimpleBillingMapper());

    private Billing billingWith(Statuses status) {
        final Billing billing = new Billing();
        billing.setId(1L);
        billing.setName("old");
        final Payment payment = new Payment();
        payment.setValue(BigDecimal.TEN);
        payment.setPaymentStatuses(new ArrayList<>(List.of(new PaymentStatus(new Status(status.getId(), status.name())))));
        billing.setPayments(new ArrayList<>(List.of(payment)));
        when(repository.findByCode("BAAAAA")).thenReturn(Optional.of(billing));
        return billing;
    }

    private SimpleBilling update() {
        return new SimpleBilling("new", "d", new BigDecimal("20.00"), "o", 1L, 1L,
                List.of(new SimplePayment(2, new BigDecimal("20.00"), null, Types.CREDIT_CARD)));
    }

    @Test
    @DisplayName("Open billing is replaced: new name, new amount, new payments")
    void editsOpenBilling() {
        billingWith(Statuses.PENDING);

        when(repository.save(org.mockito.ArgumentMatchers.any(Billing.class))).thenAnswer(i -> i.getArgument(0));
        service.update("BAAAAA", update());
        final Billing result = repository.findByCode("BAAAAA").get();

        assertEquals("new", result.getName());
        assertEquals(new BigDecimal("20.00"), result.getAmount());
        assertEquals(2, result.getPayments().size());
    }

    @Test
    @DisplayName("An edit without payments is refused instead of dropping the existing ones")
    void refusesEditWithoutPayments() {
        final Billing billing = billingWith(Statuses.PENDING);
        final SimpleBilling empty = new SimpleBilling("new", "d", new BigDecimal("20.00"), "o", 1L, 1L, List.of());

        assertEquals("PAYMENTS_REQUIRED", assertThrows(UnprocessableEntityException.class, () -> service.update("BAAAAA", empty)).getCode());
        assertEquals(1, billing.getPayments().size());
    }

    @Test
    @DisplayName("Billing with a COMPLETED or CANCELED payment cannot be edited")
    void refusesNonOpenBilling() {
        for (Statuses status : new Statuses[]{Statuses.COMPLETED, Statuses.CANCELED}) {
            billingWith(status);
            assertEquals("BILLING_NOT_EDITABLE", assertThrows(UnprocessableEntityException.class, () -> service.update("BAAAAA", update())).getCode());
        }
    }
}
