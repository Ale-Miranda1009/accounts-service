package com.bankconnect.accounts.controller;

import com.bankconnect.accounts.dto.AccountRequest;
import com.bankconnect.accounts.dto.AccountResponse;
import com.bankconnect.accounts.dto.AccountStatusRequest;
import com.bankconnect.accounts.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Cuentas", description = "Alta y consulta de cuentas bancarias")
@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @Operation(summary = "Crear una cuenta para un cliente existente")
    @PostMapping
    public ResponseEntity<AccountResponse> create(@Valid @RequestBody AccountRequest request) {
        AccountResponse created = accountService.create(request);
        return ResponseEntity.created(URI.create("/accounts/" + created.id())).body(created);
    }

    @Operation(summary = "Consultar una cuenta por su id")
    @GetMapping("/{id}")
    public AccountResponse findById(@PathVariable Long id) {
        return accountService.findById(id);
    }

    @Operation(summary = "Listar todas las cuentas")
    @GetMapping
    public List<AccountResponse> findAll() {
        return accountService.findAll();
    }

    @Operation(summary = "Cerrar o reabrir una cuenta. Una cuenta nunca se borra")
    @PatchMapping("/{id}/status")
    public AccountResponse changeStatus(@PathVariable Long id,
                                        @Valid @RequestBody AccountStatusRequest request) {
        return accountService.changeStatus(id, request);
    }
}
