package com.pharmastock.repository;

import com.pharmastock.entity.PharmacyProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface PharmacyProfileRepository extends JpaRepository<PharmacyProfile, Long> {
    /** Row lock used while allocating invoice / PO / return numbers. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PharmacyProfile> findWithLockingById(Long id);
}
