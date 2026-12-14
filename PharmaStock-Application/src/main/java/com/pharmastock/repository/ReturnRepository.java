package com.pharmastock.repository;

import com.pharmastock.entity.ReturnStatus;
import com.pharmastock.entity.ReturnTransaction;
import com.pharmastock.entity.ReturnType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReturnRepository extends JpaRepository<ReturnTransaction, Long> {
    List<ReturnTransaction> findByTypeOrderByIdDesc(ReturnType type);
    List<ReturnTransaction> findByTypeAndCreatedByIdOrderByIdDesc(ReturnType type, Long userId);
    List<ReturnTransaction> findBySaleIdOrderByIdDesc(Long saleId);
    List<ReturnTransaction> findBySupplierIdAndTypeOrderByIdDesc(Long supplierId, ReturnType type);
    long countByTypeAndStatus(ReturnType type, ReturnStatus status);

    @Query("select r from ReturnTransaction r where r.createdAt >= :from and r.createdAt < :to order by r.id desc")
    List<ReturnTransaction> findBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
