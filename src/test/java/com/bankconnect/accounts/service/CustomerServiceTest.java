package com.bankconnect.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankconnect.accounts.dto.CustomerRequest;
import com.bankconnect.accounts.dto.CustomerResponse;
import com.bankconnect.accounts.entity.Customer;
import com.bankconnect.accounts.exception.DuplicateResourceException;
import com.bankconnect.accounts.exception.ResourceNotFoundException;
import com.bankconnect.accounts.repository.CustomerRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService customerService;

    @Test
    @DisplayName("crea un cliente y le asigna la fecha de creacion")
    void createShouldPersistCustomer() {
        CustomerRequest request = new CustomerRequest("Ana Martinez", "ana@example.com");
        when(customerRepository.existsByEmail("ana@example.com")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        CustomerResponse response = customerService.create(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.fullName()).isEqualTo("Ana Martinez");
        assertThat(response.email()).isEqualTo("ana@example.com");
        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    @DisplayName("rechaza un cliente con un email ya registrado")
    void createShouldRejectDuplicatedEmail() {
        CustomerRequest request = new CustomerRequest("Ana Martinez", "ana@example.com");
        when(customerRepository.existsByEmail("ana@example.com")).thenReturn(true);

        assertThatThrownBy(() -> customerService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("ana@example.com");

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    @DisplayName("lanza ResourceNotFoundException si el cliente no existe")
    void findByIdShouldThrowWhenMissing() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("devuelve el cliente cuando existe")
    void findByIdShouldReturnCustomer() {
        Customer customer = new Customer("Ana Martinez", "ana@example.com");
        ReflectionTestUtils.setField(customer, "id", 7L);
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer));

        CustomerResponse response = customerService.findById(7L);

        assertThat(response.id()).isEqualTo(7L);
        verify(customerRepository, never()).existsByEmail(anyString());
    }
}
