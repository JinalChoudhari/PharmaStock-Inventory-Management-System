package com.pharmastock.repository;

import com.pharmastock.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    List<Supplier> findByActiveTrueOrderByNameAsc();

    @Query("select s from Supplier s where lower(s.name) like lower(concat('%', :q, '%')) "
            + "or lower(coalesce(s.contactPerson,'')) like lower(concat('%', :q, '%')) "
            + "or coalesce(s.phone,'') like concat('%', :q, '%') or lower(coalesce(s.gstNumber,'')) like lower(concat('%', :q, '%')) "
            + "order by s.name")
    List<Supplier> search(@Param("q") String q);
}
