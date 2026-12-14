package com.pharmastock.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Single-row table (id = 1): pharmacy details, numbering counters and system settings. */
@Entity
@Table(name = "pharmacy_profile")
@Getter @Setter @NoArgsConstructor
public class PharmacyProfile {
    @Id
    private Long id = 1L;

    @Column(nullable = false, length = 150)
    private String name = "PharmaStock Pharmacy";
    @Column(length = 255) private String address;
    @Column(length = 30) private String phone;
    @Column(length = 100) private String email;
    @Column(length = 20) private String gstin;
    @Column(length = 100) private String drugLicense;
    @Column(length = 255) private String invoiceFooter;
    @Column(length = 10) private String invoicePrefix = "INV";
    @Column(length = 10) private String poPrefix = "PO";
    @Column(length = 10) private String returnPrefix = "RET";

    private long invoiceCounter = 0;
    private long poCounter = 0;
    private long returnCounter = 0;

    /** Batches expiring within this many days raise near-expiry alerts. */
    private int expiryAlertDays = 90;
    /** Default reorder level suggested for new medicines. */
    private int defaultReorderLevel = 10;
    /** Highest bill discount (percent) that Pharmacy Staff may apply. */
    @Column(precision = 5, scale = 2)
    private BigDecimal maxStaffDiscountPercent = new BigDecimal("5.00");
    /** Highest bill discount (percent) for Manager/Admin. */
    @Column(precision = 5, scale = 2)
    private BigDecimal maxManagerDiscountPercent = new BigDecimal("50.00");
}
