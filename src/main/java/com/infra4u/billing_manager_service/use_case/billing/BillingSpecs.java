package com.infra4u.billing_manager_service.use_case.billing;

import com.infra4u.billing_manager_service.entity.Billing;
import com.infra4u.billing_manager_service.entity.Payment;
import com.infra4u.billing_manager_service.entity.PaymentStatus;
import com.infra4u.billing_manager_service.use_case.payment_status.Statuses;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Billing search, built with the Criteria API on purpose: the same rule written as an {@code @Query} makes the
 * Hibernate HQL parser (ANTLR) need ~384 MB of heap at startup, the Criteria tree is built per request and costs nothing then.
 * <p>
 * The status rule is the one of {@code LoadedBillingMapper.status}; keep them in step (StatusFilterIntegrationTest compares them).
 */
public final class BillingSpecs {

    private BillingSpecs() {
    }

    public static Specification<Billing> filter(Long service, LocalDateTime start, LocalDateTime end, Long user,
                                                String code, String order, Collection<Statuses> statuses) {
        return (root, query, cb) -> {
            final List<Predicate> all = new ArrayList<>();
            all.add(cb.equal(root.get("serviceId"), service));
            if (start != null) {
                all.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("createdAt"), start));
            }
            if (end != null) {
                all.add(cb.lessThanOrEqualTo(root.<LocalDateTime>get("createdAt"), end));
            }
            if (user != null) {
                all.add(cb.equal(root.get("userId"), user));
            }
            if (code != null) {
                all.add(cb.equal(root.get("code"), code));
            }
            if (order != null) {
                all.add(cb.equal(root.get("orderId"), order));
            }
            if (statuses != null && !statuses.isEmpty()) {
                all.add(cb.or(statuses.stream().map(s -> status(s, root, query, cb)).toArray(Predicate[]::new)));
            }
            return cb.and(all.toArray(new Predicate[0]));
        };
    }

    private static Predicate status(Statuses status, Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return switch (status) {
            case PENDING -> pending(root, query, cb);
            case COMPLETED -> cb.and(covered(root, query, cb), allIn(Statuses.COMPLETED, root, query, cb));
            case CANCELED -> cb.and(covered(root, query, cb), allIn(Statuses.CANCELED, root, query, cb));
            case LATE -> cb.and(covered(root, query, cb), anyIn(Statuses.LATE, root, query, cb));
            case IN_PROGRESS -> cb.and(covered(root, query, cb),
                    cb.not(allIn(Statuses.COMPLETED, root, query, cb)),
                    cb.not(allIn(Statuses.CANCELED, root, query, cb)),
                    cb.not(anyIn(Statuses.LATE, root, query, cb)));
            // the rule never produces these two
            case FAILED, REFUND -> cb.disjunction();
        };
    }

    /** No payments, or they add up to less than the amount. */
    private static Predicate pending(Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return cb.or(cb.not(hasPayment(null, root, query, cb)), underAmount(root, query, cb));
    }

    /** Has payments that add up to the amount: the status then depends on the payments themselves. */
    private static Predicate covered(Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return cb.and(hasPayment(null, root, query, cb), cb.not(underAmount(root, query, cb)));
    }

    private static Predicate underAmount(Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        final Subquery<BigDecimal> total = query.subquery(BigDecimal.class);
        final Root<Payment> p = total.from(Payment.class);
        total.select(cb.sum(p.<BigDecimal>get("value"))).where(cb.equal(p.get("billing"), root));
        return cb.lessThan(total, root.<BigDecimal>get("amount"));
    }

    /** Every payment is currently in this status. */
    private static Predicate allIn(Statuses status, Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return cb.not(hasPayment((p, sub) -> cb.notEqual(cb.coalesce(currentStatus(p, sub, cb), 0L), status.getId()),
                root, query, cb));
    }

    /** At least one payment is currently in this status. */
    private static Predicate anyIn(Statuses status, Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return hasPayment((p, sub) -> cb.equal(currentStatus(p, sub, cb), status.getId()), root, query, cb);
    }

    /** EXISTS (a payment of the billing, that also meets {@code condition}). */
    private static Predicate hasPayment(BiFunction<Root<Payment>, Subquery<Integer>, Predicate> condition,
                                        Root<Billing> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        final Subquery<Integer> sub = query.subquery(Integer.class);
        final Root<Payment> p = sub.from(Payment.class);
        Predicate where = cb.equal(p.get("billing"), root);
        if (condition != null) {
            where = cb.and(where, condition.apply(p, sub));
        }
        sub.select(cb.literal(1)).where(where);
        return cb.exists(sub);
    }

    /** Status id of the latest status row of the payment. */
    private static Expression<Long> currentStatus(Root<Payment> p, Subquery<Integer> parent, CriteriaBuilder cb) {
        final Subquery<Long> current = parent.subquery(Long.class);
        final Root<PaymentStatus> ps = current.from(PaymentStatus.class);
        final Subquery<Long> last = current.subquery(Long.class);
        final Root<PaymentStatus> l = last.from(PaymentStatus.class);
        last.select(cb.max(l.<Long>get("id"))).where(cb.equal(l.get("payment"), p));
        current.select(ps.get("status").<Long>get("id"))
                .where(cb.equal(ps.get("payment"), p), cb.equal(ps.<Long>get("id"), last));
        return current;
    }
}
