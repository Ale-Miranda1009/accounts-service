package com.bankconnect.accounts.controller;

import com.bankconnect.accounts.dto.MovementRequest;
import com.bankconnect.accounts.dto.TransactionResponse;
import com.bankconnect.accounts.dto.TransferRequest;
import com.bankconnect.accounts.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Transacciones", description = "Depositos, retiros, transferencias y movimientos")
@RestController
@RequestMapping("/accounts/{accountId}")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @Operation(summary = "Ingresar dinero en una cuenta")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/deposits")
    public TransactionResponse deposit(@PathVariable Long accountId,
                                       @Valid @RequestBody MovementRequest request) {
        return transactionService.deposit(accountId, request);
    }

    @Operation(summary = "Retirar dinero de una cuenta")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/withdrawals")
    public TransactionResponse withdraw(@PathVariable Long accountId,
                                        @Valid @RequestBody MovementRequest request) {
        return transactionService.withdraw(accountId, request);
    }

    @Operation(summary = "Transferir dinero a otra cuenta")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/transfers")
    public TransactionResponse transfer(@PathVariable Long accountId,
                                        @Valid @RequestBody TransferRequest request) {
        return transactionService.transfer(accountId, request);
    }

    @Operation(summary = "Listar los movimientos de una cuenta")
    @GetMapping("/transactions")
    public List<TransactionResponse> findByAccount(@PathVariable Long accountId) {
        return transactionService.findByAccountId(accountId);
    }
}
