package com.bankconnect.accounts.controller;

import com.bankconnect.accounts.dto.AccountResponse;
import com.bankconnect.accounts.dto.CustomerRequest;
import com.bankconnect.accounts.dto.CustomerResponse;
import com.bankconnect.accounts.service.AccountService;
import com.bankconnect.accounts.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Clientes", description = "Alta y consulta de clientes del banco")
@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final AccountService accountService;

    public CustomerController(CustomerService customerService, AccountService accountService) {
        this.customerService = customerService;
        this.accountService = accountService;
    }

    @Operation(summary = "Crear un cliente")
    @PostMapping
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request) {
        CustomerResponse created = customerService.create(request);
        return ResponseEntity.created(URI.create("/customers/" + created.id())).body(created);
    }

    @Operation(summary = "Consultar un cliente por su id")
    @GetMapping("/{id}")
    public CustomerResponse findById(@PathVariable Long id) {
        return customerService.findById(id);
    }

    @Operation(summary = "Listar todos los clientes")
    @GetMapping
    public List<CustomerResponse> findAll() {
        return customerService.findAll();
    }

    @Operation(summary = "Listar las cuentas de un cliente")
    @GetMapping("/{id}/accounts")
    public List<AccountResponse> findAccounts(@PathVariable Long id) {
        return accountService.findByCustomerId(id);
    }
}
