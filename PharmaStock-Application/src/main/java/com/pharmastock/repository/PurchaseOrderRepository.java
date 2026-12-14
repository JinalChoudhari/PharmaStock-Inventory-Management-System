package com.pharmastock.repository;

import com.pharmastock.entity.PurchaseOrder;
import com.pharmastock.entity.PurchaseStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findAllByOrderByIdDesc();
    List<PurchaseOrder> findByStatusOrderByIdDesc(PurchaseStatus status);
    List<PurchaseOrder> findBySupplierIdOrderByIdDesc(Long supplierId);
    List<PurchaseOrder> findByOrderDateBetweenOrderByIdDesc(LocalDate from, LocalDate to);
    long countByStatusIn(Collection<PurchaseStatus> statuses);
    List<PurchaseOrder> findByStatusInOrderByIdDesc(Collection<PurchaseStatus> statuses);
}
