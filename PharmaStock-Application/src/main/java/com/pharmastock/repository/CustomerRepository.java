package com.pharmastock.repository;

import com.pharmastock.entity.Customer;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    @Query("select c from Customer c where lower(c.name) like lower(concat('%', :q, '%')) "
            + "or coalesce(c.phone,'') like concat('%', :q, '%') or lower(coalesce(c.email,'')) like lower(concat('%', :q, '%')) "
            + "order by c.name")
    List<Customer> search(@Param("q") String q, Pageable pageable);
}
