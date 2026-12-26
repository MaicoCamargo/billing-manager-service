package com.infra4u.billing_manager_service.use_case.http.response;

import org.springframework.data.domain.Page;

public record Pagination(
        int total,
        int lastPage,
        int prevPage,
        int nextPage,
        int perPage,
        int currentPage,
        int totalItemPage
) {
    public static Pagination of(Page<?> page){
        // pages are 1-based, like the page request parameter; 0 means no pages at all
        final int last = page.getTotalPages();
        final int current = last == 0 ? 0 : page.getNumber() + 1;
        final int prevPage = Math.max(current - 1, last == 0 ? 0 : 1);
        final int nextPage = Math.min(current + 1, last);
        return new Pagination((int) page.getTotalElements(), last, prevPage, nextPage, page.getSize(), current, page.getNumberOfElements());
    }
}