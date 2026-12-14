package com.pharmastock.repository;

import com.pharmastock.entity.Medicine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    boolean existsByCodeIgnoreCase(String code);
    boolean existsByBarcode(String barcode);
    Optional<Medicine> findByBarcode(String barcode);
    Optional<Medicine> findByCodeIgnoreCase(String code);
    long countByCategoryId(Long categoryId);
    long countByActiveTrue();
    List<Medicine> findByActiveTrueOrderByNameAsc();
    List<Medicine> findTop5ByOrderByIdDesc();

    /** Use categoryId = 0 for "all categories", activeFilter = 0 all / 1 active / 2 inactive. */
    @Query("select m from Medicine m where "
            + "(lower(m.name) like lower(concat('%', :q, '%')) or lower(coalesce(m.genericName,'')) like lower(concat('%', :q, '%')) "
            + "or lower(coalesce(m.brand,'')) like lower(concat('%', :q, '%')) or lower(m.code) like lower(concat('%', :q, '%')) "
            + "or coalesce(m.barcode,'') = :q) "
            + "and (:categoryId = 0L or m.category.id = :categoryId) "
            + "and lower(coalesce(m.manufacturer,'')) like lower(concat('%', :manufacturer, '%')) "
            + "and (:activeFilter = 0 or (:activeFilter = 1 and m.active = true) or (:activeFilter = 2 and m.active = false)) "
            + "order by m.name")
    List<Medicine> search(@Param("q") String q, @Param("categoryId") Long categoryId,
                          @Param("manufacturer") String manufacturer, @Param("activeFilter") int activeFilter);
}
