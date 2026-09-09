package com.bankconnect.accounts.service;

import com.bankconnect.accounts.dto.AccountRequest;
import com.bankconnect.accounts.dto.AccountResponse;
import com.bankconnect.accounts.dto.AccountStatusRequest;
import com.bankconnect.accounts.entity.Account;
import com.bankconnect.accounts.entity.AccountStatus;
import com.bankconnect.accounts.entity.Customer;
import com.bankconnect.accounts.exception.BusinessException;
import com.bankconnect.accounts.exception.DuplicateResourceException;
import com.bankconnect.accounts.exception.ResourceNotFoundException;
import com.bankconnect.accounts.repository.AccountRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerService customerService;

    public AccountService(AccountRepository accountRepository, CustomerService customerService) {
        this.accountRepository = accountRepository;
        this.customerService = customerService;
    }

    @Transactional
    public AccountResponse create(AccountRequest request) {
        if (accountRepository.existsByAccountNumber(request.accountNumber())) {
            throw new DuplicateResourceException(
                    "Ya existe una cuenta con el numero: " + request.accountNumber());
        }

        Customer owner = customerService.getCustomerOrThrow(request.customerId());

        Account account = new Account(request.accountNumber(), request.initialBalance(), owner);
        account.setCreatedAt(LocalDateTime.now());

        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public AccountResponse findById(Long id) {
        return AccountResponse.from(getAccountOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> findAll() {
        return accountRepository.findAll().stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> findByCustomerId(Long customerId) {
        customerService.getCustomerOrThrow(customerId);
        return accountRepository.findByCustomerId(customerId).stream()
                .map(AccountResponse::from)
                .toList();
    }

    // una cuenta no se borra nunca de la base de datos, solo cambia de estado.
    // si se borrara la fila, sus movimientos apuntarian a una cuenta que ya no existe
    @Transactional
    public AccountResponse changeStatus(Long id, AccountStatusRequest request) {
        Account account = getAccountOrThrow(id);
        AccountStatus target = request.status();

        if (account.getStatus() == target) {
            return AccountResponse.from(account);
        }

        if (target == AccountStatus.DELETED && !account.isEmpty()) {
            throw new BusinessException(
                    "No se puede eliminar la cuenta " + id + " porque todavia tiene saldo: "
                            + account.getBalance() + ". Retira o transfiere el dinero primero.");
        }

        account.setStatus(target);
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public Account getActiveAccountOrThrow(Long id) {
        Account account = getAccountOrThrow(id);
        requireActive(account);
        return account;
    }

    public static void requireActive(Account account) {
        if (account.isActive()) {
            return;
        }
        String motivo = account.isDeleted() ? "eliminada" : "inactiva";
        throw new BusinessException(
                "La cuenta " + account.getId() + " esta " + motivo + " y no admite movimientos.");
    }

    @Transactional(readOnly = true)
    public Account getAccountOrThrow(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Cuenta", id));
    }
}
