package com.bankconnect.accounts.service;

import com.bankconnect.accounts.dto.CustomerRequest;
import com.bankconnect.accounts.dto.CustomerResponse;
import com.bankconnect.accounts.entity.Customer;
import com.bankconnect.accounts.exception.DuplicateResourceException;
import com.bankconnect.accounts.exception.ResourceNotFoundException;
import com.bankconnect.accounts.repository.CustomerRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        if (customerRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Ya existe un cliente con el email: " + request.email());
        }

        Customer customer = new Customer(request.fullName(), request.email());
        customer.setCreatedAt(LocalDateTime.now());

        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return CustomerResponse.from(getCustomerOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> findAll() {
        return customerRepository.findAll().stream()
                .map(CustomerResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Customer getCustomerOrThrow(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Cliente", id));
    }
}
