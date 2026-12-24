package com.infra4u.billing_manager_service.use_case.billing.model.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public record SimpleBilling(String name,
                            String description,
                            @NotNull @Positive BigDecimal amount,
                            String order,
                            Long user,
                            Long service,
                            @NotEmpty @Valid List<SimplePayment> payments) {

}
