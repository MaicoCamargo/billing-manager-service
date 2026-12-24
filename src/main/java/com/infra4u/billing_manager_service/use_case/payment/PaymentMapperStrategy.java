package com.infra4u.billing_manager_service.use_case.payment;


public interface PaymentMapperStrategy <R, P> {
    R map(P data);

}
