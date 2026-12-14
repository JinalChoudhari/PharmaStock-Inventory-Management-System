package com.pharmastock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** One received batch of a medicine. Batch-level quantities are the source of truth for stock. */
@Entity
@Table(name = "medicine_batches",
        uniqueConstraints = @UniqueConstraint(name = "uk_batch_medicine_supplier_no",
                columnNames = {"medicine_id", "supplier_id", "batch_number"}))
@Getter @Setter @NoArgsConstructor
public class MedicineBatch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "medicine_id")
    private Medicine medicine;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id")
    private PurchaseOrder purchaseOrder;

    @Column(nullable = false, length = 50)
    private String batchNumber;

    private LocalDate manufacturingDate;

    @Column(nullable = false)
    private LocalDate expiryDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal purchasePrice = BigDecimal.ZERO;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice = BigDecimal.ZERO;

    private int quantityReceived;
    /** Sellable units (only sold while the batch is not expired). */
    private int saleableQty;
    private int quarantinedQty;
    private int damagedQty;
    /** Units written off as expired. */
    private int expiredQty;
    private int returnedToSupplierQty;

    private LocalDateTime createdAt;

    @Version
    private Long version;

    @PrePersist
    void onCreate() { createdAt = LocalDateTime.now(); }

    public boolean isExpired() {
        return expiryDate != null && expiryDate.isBefore(LocalDate.now());
    }

    public long getDaysToExpiry() {
        return ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
    }

    /** Units that can actually be sold today. */
    public int getSellableNow() {
        return isExpired() ? 0 : saleableQty;
    }
}
