package com.pharmastock.repository;

import com.pharmastock.entity.StockAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {
    List<StockAdjustment> findTop200ByOrderByIdDesc();
    List<StockAdjustment> findTop8ByOrderByIdDesc();
}
