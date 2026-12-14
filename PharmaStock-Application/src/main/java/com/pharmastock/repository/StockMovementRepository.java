package com.pharmastock.repository;

import com.pharmastock.entity.StockMovement;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    List<StockMovement> findByBatchIdOrderByIdDesc(Long batchId);
    List<StockMovement> findByMedicineIdOrderByIdDesc(Long medicineId, Pageable pageable);

    @Query("select m from StockMovement m where m.createdAt >= :from and m.createdAt < :to order by m.id desc")
    List<StockMovement> findBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, Pageable pageable);
}
