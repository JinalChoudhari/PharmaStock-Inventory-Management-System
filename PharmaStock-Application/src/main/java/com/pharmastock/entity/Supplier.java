package com.pharmastock.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "suppliers")
@Getter @Setter @NoArgsConstructor
public class Supplier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Company name is required")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String name;

    @Size(max = 100) @Column(length = 100) private String contactPerson;

    @NotBlank(message = "Phone is required")
    @Size(max = 30)
    @Column(nullable = false, length = 30)
    private String phone;

    @Email(message = "Enter a valid email") @Size(max = 100)
    @Column(length = 100) private String email;

    @Size(max = 255) @Column(length = 255) private String address;
    @Size(max = 20) @Column(length = 20) private String gstNumber;
    @Size(max = 100) @Column(length = 100) private String licenseNumber;
    @Size(max = 100) @Column(length = 100) private String paymentTerms;

    @Column(nullable = false)
    private boolean active = true;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { createdAt = LocalDateTime.now(); }
}
