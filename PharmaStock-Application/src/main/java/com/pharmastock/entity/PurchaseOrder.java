package com.pharmastock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_orders")
@Getter @Setter @NoArgsConstructor
public class PurchaseOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String poNumber;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    private LocalDate orderDate;
    private LocalDate expectedDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PurchaseStatus status = PurchaseStatus.DRAFT;

    @Column(length = 60) private String supplierInvoiceNumber;
    @Column(length = 500) private String notes;

    @Column(precision = 12, scale = 2) private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal discountTotal = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal taxTotal = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal grandTotal = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal paidAmount = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by")
    private User createdBy;

    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<PurchaseItem> items = new ArrayList<>();

    @PrePersist
    void onCreate() { createdAt = LocalDateTime.now(); }

    public BigDecimal getBalance() {
        return grandTotal.subtract(paidAmount);
    }

    public boolean isEditable() { return status == PurchaseStatus.DRAFT; }
    public boolean isReceivable() {
        return status == PurchaseStatus.PENDING || status == PurchaseStatus.PARTIALLY_RECEIVED;
    }
}
