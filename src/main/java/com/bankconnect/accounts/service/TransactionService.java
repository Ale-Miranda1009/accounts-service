package com.bankconnect.accounts.service;

import com.bankconnect.accounts.dto.MovementRequest;
import com.bankconnect.accounts.dto.TransactionResponse;
import com.bankconnect.accounts.dto.TransferRequest;
import com.bankconnect.accounts.entity.Account;
import com.bankconnect.accounts.entity.Transaction;
import com.bankconnect.accounts.entity.TransactionType;
import com.bankconnect.accounts.exception.BusinessException;
import com.bankconnect.accounts.exception.InsufficientFundsException;
import com.bankconnect.accounts.exception.ResourceNotFoundException;
import com.bankconnect.accounts.repository.AccountRepository;
import com.bankconnect.accounts.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public TransactionResponse deposit(Long accountId, MovementRequest request) {
        Account account = lockAccount(accountId);
        account.deposit(request.amount());

        return save(TransactionType.DEPOSIT, request.amount(), request.description(), account, null);
    }

    @Transactional
    public TransactionResponse withdraw(Long accountId, MovementRequest request) {
        Account account = lockAccount(accountId);
        requireSufficientFunds(account, request.amount());
        account.withdraw(request.amount());

        return save(TransactionType.WITHDRAWAL, request.amount(), request.description(), account, null);
    }

    @Transactional
    public TransactionResponse transfer(Long sourceAccountId, TransferRequest request) {
        if (sourceAccountId.equals(request.targetAccountId())) {
            throw new BusinessException("La cuenta de origen y la de destino no pueden ser la misma");
        }

        // bloqueo siempre primero el id mas bajo. si no, dos transferencias cruzadas
        // se quedan esperandose la una a la otra y no termina ninguna
        Account source;
        Account target;
        if (sourceAccountId < request.targetAccountId()) {
            source = lockAccount(sourceAccountId);
            target = lockAccount(request.targetAccountId());
        } else {
            target = lockAccount(request.targetAccountId());
            source = lockAccount(sourceAccountId);
        }

        requireSufficientFunds(source, request.amount());

        source.withdraw(request.amount());
        target.deposit(request.amount());

        return save(TransactionType.TRANSFER, request.amount(), request.description(), source, target);
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> findByAccountId(Long accountId) {
        if (!accountRepository.existsById(accountId)) {
            throw ResourceNotFoundException.of("Cuenta", accountId);
        }

        return transactionRepository
                .findByAccountIdOrTargetAccountIdOrderByCreatedAtDesc(accountId, accountId).stream()
                .map(TransactionResponse::from)
                .toList();
    }

    private Account lockAccount(Long accountId) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> ResourceNotFoundException.of("Cuenta", accountId));
        AccountService.requireActive(account);
        return account;
    }

    private void requireSufficientFunds(Account account, BigDecimal amount) {
        if (!account.hasSufficientFunds(amount)) {
            throw new InsufficientFundsException(account.getId(), account.getBalance(), amount);
        }
    }

    private TransactionResponse save(TransactionType type, BigDecimal amount,
                                     String description, Account account, Account targetAccount) {
        Transaction transaction = new Transaction(type, amount, description, account, targetAccount);
        transaction.setCreatedAt(LocalDateTime.now());

        return TransactionResponse.from(transactionRepository.save(transaction));
    }
}
