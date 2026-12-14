package com.pharmastock.service;

import com.pharmastock.entity.Customer;
import com.pharmastock.entity.Sale;
import com.pharmastock.entity.SaleStatus;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.CustomerRepository;
import com.pharmastock.repository.SaleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CustomerService {
    private final CustomerRepository repository;
    private final SaleRepository saleRepository;
    private final AuditService auditService;

    public CustomerService(CustomerRepository repository, SaleRepository saleRepository, AuditService auditService) {
        this.repository = repository;
        this.saleRepository = saleRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Customer> search(String q, int limit) {
        return repository.search(q == null ? "" : q.trim(), PageRequest.of(0, limit));
    }

    @Transactional(readOnly = true)
    public Customer get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    @Transactional
    public Customer save(Customer form) {
        Customer c = form.getId() == null ? new Customer() : get(form.getId());
        boolean created = c.getId() == null;
        c.setName(form.getName().trim());
        c.setPhone(form.getPhone().trim());
        c.setEmail(form.getEmail() == null || form.getEmail().isBlank() ? null : form.getEmail().trim());
        c.setAddress(form.getAddress() == null || form.getAddress().isBlank() ? null : form.getAddress().trim());
        repository.save(c);
        auditService.log(created ? "CUSTOMER_CREATE" : "CUSTOMER_UPDATE", (created ? "Registered customer " : "Updated customer ") + c.getName(), "customer:" + c.getId());
        return c;
    }

    @Transactional(readOnly = true)
    public List<Sale> history(Long customerId) {
        return saleRepository.findByCustomerIdOrderByIdDesc(customerId);
    }

    @Transactional(readOnly = true)
    public BigDecimal totalPurchases(Long customerId) {
        BigDecimal total = BigDecimal.ZERO;
        for (Sale s : saleRepository.findByCustomerIdOrderByIdDesc(customerId)) {
            if (s.getStatus() == SaleStatus.COMPLETED) total = total.add(s.getGrandTotal());
        }
        return total;
    }
}
