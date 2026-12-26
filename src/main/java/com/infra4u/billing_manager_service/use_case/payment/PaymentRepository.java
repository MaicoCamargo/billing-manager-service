package com.infra4u.billing_manager_service.use_case.payment;

import com.infra4u.billing_manager_service.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByCode(String code);

    boolean existsByCode(String code);


    /** Credit card payments due by {@code expirationDate} whose CURRENT (latest) status is PENDING(1) or IN_PROGRESS(7). */
    @Query("SELECT p FROM Payment p " +
            "WHERE p.paymentType.id = 3 " +
            "AND p.expirationDate <= :expirationDate " +
            "AND (SELECT ps.status.id FROM PaymentStatus ps WHERE ps.payment = p " +
            "     AND ps.id = (SELECT MAX(last.id) FROM PaymentStatus last WHERE last.payment = p)) IN (1, 7)")
    List<Payment> findPendingCreditCardPayments(@Param("expirationDate") LocalDateTime expirationDate);
}
