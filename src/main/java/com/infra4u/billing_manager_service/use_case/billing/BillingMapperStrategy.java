package com.infra4u.billing_manager_service.use_case.billing;


public interface BillingMapperStrategy <R, P> {
    R map(P billing);
}
