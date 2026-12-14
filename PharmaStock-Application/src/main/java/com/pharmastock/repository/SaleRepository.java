package com.pharmastock.repository;

import com.pharmastock.entity.Sale;
import com.pharmastock.entity.SaleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {
    Optional<Sale> findByInvoiceNumber(String invoiceNumber);

    @Query("select s from Sale s where s.saleDate >= :from and s.saleDate < :to order by s.id desc")
    List<Sale> findBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select s from Sale s where s.saleDate >= :from and s.saleDate < :to and s.createdBy.id = :userId order by s.id desc")
    List<Sale> findBetweenForUser(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("userId") Long userId);

    List<Sale> findTop8ByOrderByIdDesc();
    List<Sale> findTop8ByCreatedByIdOrderByIdDesc(Long userId);
    List<Sale> findByCustomerIdOrderByIdDesc(Long customerId);

    @Query("select sum(s.grandTotal) from Sale s where s.status = :status and s.saleDate >= :from and s.saleDate < :to")
    BigDecimal sumBetween(@Param("status") SaleStatus status, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select sum(s.grandTotal) from Sale s where s.status = :status and s.saleDate >= :from and s.saleDate < :to and s.createdBy.id = :userId")
    BigDecimal sumBetweenForUser(@Param("status") SaleStatus status, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("userId") Long userId);

    @Query("select count(s) from Sale s where s.status = :status and s.saleDate >= :from and s.saleDate < :to and s.createdBy.id = :userId")
    long countBetweenForUser(@Param("status") SaleStatus status, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("userId") Long userId);

    @Query("select count(s) from Sale s where s.status = :status and s.saleDate >= :from and s.saleDate < :to")
    long countBetween(@Param("status") SaleStatus status, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    default BigDecimal totalBetween(SaleStatus status, LocalDateTime from, LocalDateTime to) {
        BigDecimal v = sumBetween(status, from, to);
        return v == null ? BigDecimal.ZERO : v;
    }

    default BigDecimal totalBetweenForUser(SaleStatus status, LocalDateTime from, LocalDateTime to, Long userId) {
        BigDecimal v = sumBetweenForUser(status, from, to, userId);
        return v == null ? BigDecimal.ZERO : v;
    }
}
