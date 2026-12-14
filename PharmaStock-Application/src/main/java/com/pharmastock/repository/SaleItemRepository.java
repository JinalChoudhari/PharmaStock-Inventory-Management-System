package com.pharmastock.repository;

import com.pharmastock.entity.SaleItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {
    List<SaleItem> findByBatchIdOrderByIdDesc(Long batchId);
    List<SaleItem> findByMedicineIdOrderByIdDesc(Long medicineId, Pageable pageable);

    @Query("select i from SaleItem i where i.sale.status = com.pharmastock.entity.SaleStatus.COMPLETED "
            + "and i.sale.saleDate >= :from and i.sale.saleDate < :to")
    List<SaleItem> completedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** [medicineId, medicineName, units, revenue] */
    @Query("select i.medicine.id, i.medicine.name, sum(i.quantity - i.returnedQty), sum(i.lineTotal) from SaleItem i "
            + "where i.sale.status = com.pharmastock.entity.SaleStatus.COMPLETED and i.sale.saleDate >= :from and i.sale.saleDate < :to "
            + "group by i.medicine.id, i.medicine.name order by sum(i.quantity - i.returnedQty) desc")
    List<Object[]> topSelling(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, Pageable pageable);
}
