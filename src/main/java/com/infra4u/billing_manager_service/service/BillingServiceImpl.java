package com.infra4u.billing_manager_service.service;

import com.infra4u.billing_manager_service.entity.*;
import com.infra4u.billing_manager_service.exception.NotFoundException;
import com.infra4u.billing_manager_service.exception.UnprocessableEntityException;
import com.infra4u.billing_manager_service.use_case.billing.BillingRepository;
import com.infra4u.billing_manager_service.use_case.billing.BillingService;
import com.infra4u.billing_manager_service.use_case.billing.mapper.*;
import com.infra4u.billing_manager_service.use_case.billing.model.Types;
import com.infra4u.billing_manager_service.use_case.billing.model.request.*;
import com.infra4u.billing_manager_service.use_case.billing.model.response.LoadedBilling;
import com.infra4u.billing_manager_service.use_case.http.request.PageFilter;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class BillingServiceImpl implements BillingService {

    private final BillingRepository repository;
    private final LoadedBillingMapper loadedBillingMapper;
    private final PaidBillingMapper paidBillingMapper;
    private final CreateBillingMapper createBillingMapper;
    private final SimpleBillingMapper simpleBillingMapper;
    private final Sort SORT_BY_CREATED_AT_DESC = Sort.by(Sort.Direction.DESC, "createdAt");

    @Override
    public Page<LoadedBilling> loadAll(final PageFilter pageFilter) {
        final Page<Billing> all = repository.findAll(pageFilter.map(pageFilter, SORT_BY_CREATED_AT_DESC));
        return all.map(loadedBillingMapper::map);
    }

    @Override
    public LoadedBilling create(PaidBilling paid) {
        Billing saved = saveWithFreeCodes(() -> paidBillingMapper.map(paid));
        return loadedBillingMapper.map(saved);
    }

    @Override
    public LoadedBilling create(CreateBilling billing) {
        final Billing save = saveWithFreeCodes(() -> createBillingMapper.map(billing));
        return loadedBillingMapper.map(save);
    }

    @Override
    public LoadedBilling create(SimpleBilling billing) {
        final Billing saved = saveWithFreeCodes(() -> simpleBillingMapper.map(billing));
        return loadedBillingMapper.map(saved);
    }

    @Override
    public Void cancel(String code) {
        final Optional<Billing> billingOptional = repository.findByCode(code);
        if (billingOptional.isEmpty()) {
            throw new NotFoundException("Billing with code " + code + " not found");
        }

        final Billing billing = billingOptional.get();
        final List<Payment> payments = billing.getPayments();

        if (Objects.nonNull(payments) && !payments.isEmpty()) {
            payments.forEach(payment -> {
                final PaymentStatus canceledStatus = new PaymentStatus(
                        new Status(Statuses.CANCELED.getId(), Statuses.CANCELED.name()),
                        payment);
                payment.getPaymentStatuses().add(canceledStatus);
            });
        } else {
            final Payment payment = new Payment(
                    billing.getAmount(),
                    0,
                    new PaymentType(Types.CASH_ON_DELIVERY.name(), Types.CASH_ON_DELIVERY.getId()),
                    LocalDateTime.now()
            );
            final PaymentStatus canceledStatus = new PaymentStatus(
                    new Status(Statuses.CANCELED.getId(), Statuses.CANCELED.name()),
                    payment);
            payment.setBilling(billing);
            payment.setPaymentStatuses(Collections.singletonList(canceledStatus));
            billing.setPayments(Collections.singletonList(payment));
        }
        repository.save(billing);
        return null;
    }

    @Override
    public Void del(String code) {
        final Page<Billing> found = repository.findByOrderId(code, Pageable.unpaged());
        if (found.isEmpty()) {
            throw new NotFoundException("Billing for order " + code + " not found");
        }
        if (found.getTotalElements() > 1) {
            throw new UnprocessableEntityException("MULTIPLE_BILLINGS_FOR_ORDER", "Order " + code + " matches more than one billing");
        }
        repository.delete(found.getContent().getFirst());
        return null;
    }

    /** A fresh billing (new codes) per attempt: the unique index rejects a duplicate code, so just try again. */
    private Billing saveWithFreeCodes(Supplier<Billing> factory) {
        for (int attempt = 1; ; attempt++) {
            try {
                return repository.save(factory.get());
            } catch (DataIntegrityViolationException e) {
                if (attempt == 5) {
                    throw e;
                }
            }
        }
    }

    @Override
    public LoadedBilling loadById(Long id) {
        final Optional<Billing> byId = repository.findById(id);
        if (byId.isEmpty()) {
            throw new NotFoundException("Billing with id " + id + " not found");
        }
        return loadedBillingMapper.map(byId.get());
    }

    @Override
    public Page<LoadedBilling> loadByOrder(String order) {
        final Page<Billing> byOrderId = repository.findByOrderId(order, Pageable.unpaged(SORT_BY_CREATED_AT_DESC));
        return byOrderId.map(loadedBillingMapper::map);
    }

    @Override
    public Page<LoadedBilling> loadByService(Long service, PageFilter pageFilter) {
        final Page<Billing> byServiceId = repository.findByServiceId(service,
                pageFilter.map(pageFilter, SORT_BY_CREATED_AT_DESC));
        return byServiceId.map(loadedBillingMapper::map);
    }

    @Override
    public Page<LoadedBilling> loadByService(Long service, LoadBillingQueryParams filter) {
        // @todo do filter 'status'
        final PageFilter pageFilter = new PageFilter(filter.page(), filter.size());
        LocalDateTime startDate = null;
        LocalDateTime endDate = null;
        if (Objects.nonNull(filter.startDate())) {
            startDate = filter.startDate().atStartOfDay();
        }
        if (Objects.nonNull(filter.endDate())) {
            endDate = filter.endDate().atTime(23, 59, 59);
        }
        final Page<Billing> byLoadBillingQueryParams = this.repository.findByLoadBillingQueryParams(service, startDate,
                endDate, filter.user(), filter.code(), filter.order(),
                pageFilter.map(pageFilter, SORT_BY_CREATED_AT_DESC));
        return byLoadBillingQueryParams.map(loadedBillingMapper::map);
    }

    @Override
    public LoadedBilling loadByServiceAndOrder(Long service, String order) {
        final Billing byServiceIdAndOrderId = repository.findByServiceIdAndOrderId(service, order);
        if (Objects.isNull(byServiceIdAndOrderId)) {
            return null;
        }
        return loadedBillingMapper.map(byServiceIdAndOrderId);
    }

    @Override
    @Transactional
    public LoadedBilling update(Long id, SimpleBilling data) {
        final Billing billing = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Billing not found"));
        // creating without payments is allowed, but an edit replaces them all: an empty list would silently drop every installment
        if (data.payments() == null || data.payments().isEmpty()) {
            throw new UnprocessableEntityException("PAYMENTS_REQUIRED", "An edit must carry the billing payments");
        }
        // the edit deletes and recreates every payment, which would erase history of paid, canceled or failed ones
        if (!billing.getPayments().stream().allMatch(PaymentSupport::isOpen)) {
            throw new UnprocessableEntityException("BILLING_NOT_EDITABLE", "Billing has payments that are not PENDING or IN_PROGRESS and cannot be edited");
        }
        final List<Payment> payments = simpleBillingMapper.payments(data.payments());
        payments.forEach(payment -> payment.setBilling(billing));
        if (data.name() != null) {
            billing.setName(data.name());
        }
        if (data.amount() != null) {
            billing.setAmount(data.amount());
        }
        billing.setDescription(data.description());
        billing.setUserId(data.user());
        billing.getPayments().clear();
        billing.getPayments().addAll(payments);
        billing.setInstallmentCount(payments.size());
        return loadedBillingMapper.map(repository.save(billing));
    }

    /**
     * update billing payment and amount by code
     * @param code billing code
     * @param data new values
     * @return updated values
     */
    @Override
    public LoadedBilling update(String code, SimpleBilling data) {
        final Optional<Billing> first = this.repository.findByCode(code).stream().findFirst();
        if (first.isPresent()) {
            final Billing billing = first.get();
            return this.update(billing.getId(), data);
        }
        throw new UnprocessableEntityException("BILLING_NOT_FOUND", "Billing with code " + code + " not found");
    }
}
