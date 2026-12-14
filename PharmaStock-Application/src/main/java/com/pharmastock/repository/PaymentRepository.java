package com.pharmastock.repository;

import com.pharmastock.entity.Payment;
import com.pharmastock.entity.PaymentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByPurchaseOrderIdOrderByIdDesc(Long purchaseOrderId);

    @Query("select p from Payment p where p.type = :type and p.paidAt >= :from and p.paidAt < :to order by p.paidAt")
    List<Payment> findByTypeBetween(@Param("type") PaymentType type, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
