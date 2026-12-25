package com.infra4u.billing_manager_service.use_case.http.response;

import com.infra4u.billing_manager_service.use_case.http.request.PageFilter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Objects;

public interface PageFilterStrategy {
    int DEFAULT_SIZE = 10;
    int MAX_SIZE = 100;

    default Pageable map(PageFilter pageFilter) {
        return map(pageFilter, Sort.unsorted());
    }

    /** No page and no size: everything. Otherwise a missing value gets a default and size is capped. */
    default Pageable map(PageFilter pageFilter, Sort sort) {
        if (Objects.isNull(pageFilter.page()) && Objects.isNull(pageFilter.size())) {
            return Pageable.unpaged(sort);
        }
        final int page = Objects.isNull(pageFilter.page()) || pageFilter.page() <= 0 ? 0 : pageFilter.page() - 1;
        final int size = Objects.isNull(pageFilter.size()) || pageFilter.size() <= 0
                ? DEFAULT_SIZE : Math.min(pageFilter.size(), MAX_SIZE);
        return PageRequest.of(page, size, sort);
    }
}
