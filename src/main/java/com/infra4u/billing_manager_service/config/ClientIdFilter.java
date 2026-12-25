package com.infra4u.billing_manager_service.config;

import com.infra4u.billing_manager_service.config.multi_tenant.TenantContext;
import jakarta.servlet.*;
import com.infra4u.billing_manager_service.exception.UnprocessableEntityException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Objects;

import static com.infra4u.billing_manager_service.use_case.http.request.HttpHeader.CLIENT_ID_HEADER;


@Component
@RequiredArgsConstructor
public class ClientIdFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(ClientIdFilter.class);
    private static final String ACTUATOR_BASE_PATH = "/actuator";
    private final com.infra4u.billing_manager_service.config.multi_tenant.TenantPropertySource tenantPropertySource;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;

        // Skip logging/tenant resolution for Actuator endpoints to avoid log pollution
        final String requestUri = req.getRequestURI();
        if (requestUri != null && (requestUri.equals(ACTUATOR_BASE_PATH) || requestUri.startsWith(ACTUATOR_BASE_PATH + "/"))) {
            chain.doFilter(request, response);
            return;
        }

        final String clientID = req.getHeader(CLIENT_ID_HEADER);
        try {
            if (Objects.nonNull(clientID)) {
                logger.trace("Client id: {}", clientID);
                try {
                    TenantContext.setCurrentTenant(tenantPropertySource.getTenantByClientId(clientID));
                } catch (UnprocessableEntityException e) {
                    // exception advice does not run for filters, so answer here instead of a 500
                    ((HttpServletResponse) response).sendError(HttpStatus.UNPROCESSABLE_ENTITY.value(), e.getMessage());
                    return;
                }
            }
            chain.doFilter(request, response);
        } finally {
            // threads are reused: never leak this request's tenant into the next one
            TenantContext.setCurrentTenant(null);
        }
    }
}
