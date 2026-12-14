package com.pharmastock.repository;

import com.pharmastock.entity.MedicineCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<MedicineCategory, Long> {
    Optional<MedicineCategory> findByNameIgnoreCase(String name);
    List<MedicineCategory> findAllByOrderByNameAsc();
    List<MedicineCategory> findByActiveTrueOrderByNameAsc();
}
