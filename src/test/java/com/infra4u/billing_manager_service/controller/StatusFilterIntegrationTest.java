package com.infra4u.billing_manager_service.controller;

import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class StatusFilterIntegrationTest {

    private static final String CLIENT = "test-client-id";
    private static final String SLIP_100 = "[{\"type\": \"BANK_SLIP\", \"value\": 100, \"installments\": %d}]";

    @Autowired
    private MockMvc mockMvc;

    /** @return the billing response body */
    private String create(long service, String order, String payments) throws Exception {
        final String body = "{\"name\": \"n\", \"amount\": 100, \"order\": \"" + order + "\", \"service\": " + service
                + ", \"payments\": " + payments + "}";
        return mockMvc.perform(post("/billings/simple").header("X-Client-ID", CLIENT)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String code(String billing) {
        return JsonPath.read(billing, "$.content.code");
    }

    private static List<String> installments(String billing) {
        return JsonPath.read(billing, "$.content.payments[*].installments[*].code");
    }

    private void setStatus(String installmentCode, Statuses status) throws Exception {
        mockMvc.perform(put("/payments").header("X-Client-ID", CLIENT).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"" + installmentCode + "\", \"status\": \"" + status.name() + "\"}"))
                .andExpect(status().isOk());
    }

    private String list(long service, String query) throws Exception {
        return mockMvc.perform(get("/billings/service/" + service + query).header("X-Client-ID", CLIENT))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("every status filter is applied in the query and agrees with the status each billing reports")
    void statusFilterMatchesReportedStatus() throws Exception {
        final long service = 9_000_000_000L + System.nanoTime() % 1_000_000_000L; // nobody else uses it

        final String none = code(create(service, "none", "[]"));
        final String partial = code(create(service, "partial", "[{\"type\": \"BANK_SLIP\", \"value\": 60, \"installments\": 1}]"));
        final String inProgress = code(create(service, "in-progress", SLIP_100.formatted(2)));

        final String canceled = code(create(service, "canceled", SLIP_100.formatted(1)));
        mockMvc.perform(patch("/billings/" + canceled + "/cancel").header("X-Client-ID", CLIENT)).andExpect(status().isOk());

        final String paid = create(service, "paid", SLIP_100.formatted(2));
        installments(paid).forEach(c -> uncheck(() -> setStatus(c, Statuses.COMPLETED)));

        final String late = create(service, "late", SLIP_100.formatted(2));
        setStatus(installments(late).get(0), Statuses.LATE);

        // one paid and one canceled installment: neither all paid nor all canceled
        final String mixed = create(service, "mixed", SLIP_100.formatted(2));
        setStatus(installments(mixed).get(0), Statuses.COMPLETED);
        setStatus(installments(mixed).get(1), Statuses.CANCELED);

        final Map<String, Statuses> expected = Map.of(
                none, Statuses.PENDING, partial, Statuses.PENDING, inProgress, Statuses.IN_PROGRESS,
                canceled, Statuses.CANCELED, code(paid), Statuses.COMPLETED, code(late), Statuses.LATE,
                code(mixed), Statuses.IN_PROGRESS);

        // what each billing says about itself
        final String all = list(service, "");
        final List<String> codes = JsonPath.read(all, "$.content[*].code");
        final List<String> reported = JsonPath.read(all, "$.content[*].status");
        assertEquals(expected.size(), codes.size());
        for (int i = 0; i < codes.size(); i++) {
            assertEquals(expected.get(codes.get(i)).name(), reported.get(i), "status of " + codes.get(i));
        }

        // for every status the filter returns exactly the billings reporting it (FAILED and REFUND never occur)
        for (Statuses s : Statuses.values()) {
            final Set<String> wanted = new HashSet<>();
            for (int i = 0; i < codes.size(); i++) {
                if (s.name().equals(reported.get(i))) {
                    wanted.add(codes.get(i));
                }
            }
            final List<String> found = JsonPath.read(list(service, "?status=" + s.name()), "$.content[*].code");
            assertEquals(wanted, new HashSet<>(found), "filter " + s);
        }

        // several statuses: OR between them, comma separated or repeated
        final Set<String> expectedUnion = Set.of(canceled, code(paid), code(late));
        final String comma = list(service, "?status=COMPLETED,CANCELED,LATE");
        assertEquals(expectedUnion, new HashSet<String>(JsonPath.read(comma, "$.content[*].code")));
        final String repeated = list(service, "?status=COMPLETED&status=CANCELED&status=LATE");
        assertEquals(expectedUnion, new HashSet<String>(JsonPath.read(repeated, "$.content[*].code")));
        // counted before paging, over the union
        final String unionPage = list(service, "?status=COMPLETED,CANCELED,LATE&page=1&size=2");
        assertEquals(2, ((List<?>) JsonPath.read(unionPage, "$.content")).size());
        assertEquals(3, (int) JsonPath.read(unionPage, "$.pagination.total"));
        assertEquals(2, (int) JsonPath.read(unionPage, "$.pagination.lastPage"));
        // every value but PENDING (what the fronteira asks for) leaves exactly the PENDING ones out
        final String notPending = list(service, "?status=COMPLETED,FAILED,LATE,CANCELED,REFUND,IN_PROGRESS");
        assertEquals(5, (int) JsonPath.read(notPending, "$.pagination.total"));

        // counted before paging
        final String firstPage = list(service, "?status=PENDING&page=1&size=1");
        assertEquals(1, ((List<?>) JsonPath.read(firstPage, "$.content")).size());
        assertEquals(2, (int) JsonPath.read(firstPage, "$.pagination.total"));
        assertEquals(2, (int) JsonPath.read(firstPage, "$.pagination.lastPage"));
    }

    @Test
    @DisplayName("an invalid status in the list is an error, not ignored")
    void invalidStatusIsRefused() throws Exception {
        mockMvc.perform(get("/billings/service/1?status=COMPLETED,NOPE").header("X-Client-ID", CLIENT))
                .andExpect(status().isBadRequest());
    }

    private interface Action {
        void run() throws Exception;
    }

    private static void uncheck(Action action) {
        try {
            action.run();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
