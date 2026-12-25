package com.infra4u.billing_manager_service.use_case.http.response;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaginationTest {

    @Test
    void pagesAreOneBased() {
        // second of three pages (request page=2 is PageRequest number 1)
        Pagination p = Pagination.of(new PageImpl<>(List.of(1, 2), PageRequest.of(1, 2), 5));
        assertEquals(3, p.lastPage());
        assertEquals(2, p.currentPage());
        assertEquals(1, p.prevPage());
        assertEquals(3, p.nextPage());
    }

    @Test
    void firstAndLastPageStayInRange() {
        Pagination first = Pagination.of(new PageImpl<>(List.of(1, 2), PageRequest.of(0, 2), 5));
        assertEquals(1, first.currentPage());
        assertEquals(1, first.prevPage());
        Pagination last = Pagination.of(new PageImpl<>(List.of(5), PageRequest.of(2, 2), 5));
        assertEquals(3, last.currentPage());
        assertEquals(3, last.nextPage());
    }

    @Test
    void emptyResultHasNoPages() {
        Pagination p = Pagination.of(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));
        assertEquals(0, p.lastPage());
        assertEquals(0, p.currentPage());
        assertEquals(0, p.prevPage());
        assertEquals(0, p.nextPage());
    }
}
