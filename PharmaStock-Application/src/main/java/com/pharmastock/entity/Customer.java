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
@Table(name = "customers")
@Getter @Setter @NoArgsConstructor
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Customer name is required")
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String name;

    @NotBlank(message = "Phone is required")
    @Size(max = 30)
    @Column(nullable = false, length = 30)
    private String phone;

    @Email(message = "Enter a valid email") @Size(max = 100)
    @Column(length = 100) private String email;

    @Size(max = 255) @Column(length = 255) private String address;

    private LocalDateTime registeredAt;

    @PrePersist
    void onCreate() { registeredAt = LocalDateTime.now(); }
}
