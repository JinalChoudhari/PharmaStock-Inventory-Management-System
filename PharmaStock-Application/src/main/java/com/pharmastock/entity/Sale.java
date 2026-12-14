package com.pharmastock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales")
@Getter @Setter @NoArgsConstructor
public class Sale {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    private LocalDateTime saleDate;

    @Column(precision = 12, scale = 2) private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(precision = 5, scale = 2) private BigDecimal discountPercent = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal discountAmount = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal taxAmount = BigDecimal.ZERO;
    @Column(precision = 12, scale = 2) private BigDecimal grandTotal = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod paymentMethod = PaymentMethod.CASH;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleStatus status = SaleStatus.COMPLETED;

    @Column(length = 255) private String cancelReason;
    @Column(length = 255) private String notes;
    private boolean prescriptionVerified;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<SaleItem> items = new ArrayList<>();

    public String getCustomerName() {
        return customer == null ? "Walk-in Customer" : customer.getName();
    }
}
