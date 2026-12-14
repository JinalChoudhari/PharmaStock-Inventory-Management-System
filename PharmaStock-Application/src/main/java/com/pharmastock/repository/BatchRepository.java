package com.pharmastock.repository;

import com.pharmastock.entity.MedicineBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BatchRepository extends JpaRepository<MedicineBatch, Long> {

    List<MedicineBatch> findByMedicineIdOrderByExpiryDateAsc(Long medicineId);
    List<MedicineBatch> findAllByOrderByExpiryDateAsc();
    List<MedicineBatch> findBySupplierIdOrderByExpiryDateAsc(Long supplierId);

    @Query("select b from MedicineBatch b where b.medicine.id = :medicineId and b.supplier.id = :supplierId and b.batchNumber = :batchNumber")
    Optional<MedicineBatch> findDuplicate(@Param("medicineId") Long medicineId, @Param("supplierId") Long supplierId,
                                          @Param("batchNumber") String batchNumber);

    @Query("select b from MedicineBatch b where b.medicine.id = :medicineId and b.supplier is null and b.batchNumber = :batchNumber")
    Optional<MedicineBatch> findDuplicateNoSupplier(@Param("medicineId") Long medicineId, @Param("batchNumber") String batchNumber);

    /** Row-locked, FEFO-ordered saleable batches for a sale. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MedicineBatch b where b.medicine.id = :medicineId and b.saleableQty > 0 "
            + "and b.expiryDate >= :today order by b.expiryDate asc, b.id asc")
    List<MedicineBatch> lockSaleableBatches(@Param("medicineId") Long medicineId, @Param("today") LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MedicineBatch b where b.id = :id")
    Optional<MedicineBatch> lockById(@Param("id") Long id);

    /** Saleable (non-expired) stock per medicine: [medicineId, sum]. */
    @Query("select b.medicine.id, sum(b.saleableQty) from MedicineBatch b where b.expiryDate >= :today group by b.medicine.id")
    List<Object[]> saleableTotals(@Param("today") LocalDate today);

    @Query("select sum(b.saleableQty) from MedicineBatch b where b.medicine.id = :medicineId and b.expiryDate >= :today")
    Long saleableSum(@Param("medicineId") Long medicineId, @Param("today") LocalDate today);

    default long saleableFor(Long medicineId, LocalDate today) {
        Long v = saleableSum(medicineId, today);
        return v == null ? 0L : v;
    }

    long countByMedicineId(Long medicineId);

    @Query("select b from MedicineBatch b where b.saleableQty > 0 and b.expiryDate < :today order by b.expiryDate")
    List<MedicineBatch> expiredWithStock(@Param("today") LocalDate today);

    @Query("select b from MedicineBatch b where b.saleableQty > 0 and b.expiryDate >= :today and b.expiryDate <= :until order by b.expiryDate")
    List<MedicineBatch> expiringBetween(@Param("today") LocalDate today, @Param("until") LocalDate until);

    @Query("select count(b) from MedicineBatch b where b.saleableQty > 0 and b.expiryDate < :today")
    long countExpiredWithStock(@Param("today") LocalDate today);

    @Query("select count(b) from MedicineBatch b where b.saleableQty > 0 and b.expiryDate >= :today and b.expiryDate <= :until")
    long countExpiringBetween(@Param("today") LocalDate today, @Param("until") LocalDate until);
}
