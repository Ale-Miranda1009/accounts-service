package com.bankconnect.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerService customerService;

    @InjectMocks
    private AccountService accountService;

    private Customer customer(Long id) {
        Customer customer = new Customer("Ana Martinez", "ana@example.com");
        ReflectionTestUtils.setField(customer, "id", id);
        return customer;
    }

    @Test
    @DisplayName("crea una cuenta asociada a un cliente existente")
    void createShouldPersistAccount() {
        AccountRequest request = new AccountRequest("ES-0001", new BigDecimal("1500.00"), 1L);
        when(accountRepository.existsByAccountNumber("ES-0001")).thenReturn(false);
        when(customerService.getCustomerOrThrow(1L)).thenReturn(customer(1L));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> {
            Account saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        AccountResponse response = accountService.create(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.accountNumber()).isEqualTo("ES-0001");
        assertThat(response.balance()).isEqualByComparingTo("1500.00");
        assertThat(response.customerId()).isEqualTo(1L);
        assertThat(response.customerName()).isEqualTo("Ana Martinez");
        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    @DisplayName("rechaza un numero de cuenta ya existente")
    void createShouldRejectDuplicatedAccountNumber() {
        AccountRequest request = new AccountRequest("ES-0001", BigDecimal.TEN, 1L);
        when(accountRepository.existsByAccountNumber("ES-0001")).thenReturn(true);

        assertThatThrownBy(() -> accountService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("ES-0001");

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @DisplayName("propaga el error cuando el cliente de la cuenta no existe")
    void createShouldFailWhenCustomerMissing() {
        AccountRequest request = new AccountRequest("ES-0002", BigDecimal.TEN, 99L);
        when(accountRepository.existsByAccountNumber("ES-0002")).thenReturn(false);
        when(customerService.getCustomerOrThrow(99L))
                .thenThrow(ResourceNotFoundException.of("Cliente", 99L));

        assertThatThrownBy(() -> accountService.create(request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @DisplayName("lanza ResourceNotFoundException si la cuenta no existe")
    void findByIdShouldThrowWhenMissing() {
        when(accountRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    private Account account(Long id, String balance) {
        Account account = new Account("ES-0001", new BigDecimal(balance), customer(1L));
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    @Test
    @DisplayName("una cuenta nace activa")
    void newAccountShouldBeActive() {
        assertThat(account(1L, "0.00").getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    @DisplayName("elimina una cuenta a cero y conserva la fila en la base de datos")
    void changeStatusShouldDeleteEmptyAccount() {
        Account stored = account(1L, "0.00");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(stored));
        when(accountRepository.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));

        AccountResponse response =
                accountService.changeStatus(1L, new AccountStatusRequest(AccountStatus.DELETED));

        assertThat(response.status()).isEqualTo(AccountStatus.DELETED);

        verify(accountRepository).save(stored);
        verify(accountRepository, never()).delete(any(Account.class));
    }

    @Test
    @DisplayName("no deja eliminar una cuenta que todavia tiene saldo")
    void changeStatusShouldRejectDeleteWithBalance() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account(1L, "1500.00")));

        assertThatThrownBy(() ->
                accountService.changeStatus(1L, new AccountStatusRequest(AccountStatus.DELETED)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("todavia tiene saldo");

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    @DisplayName("inactivar si permite dejar saldo en la cuenta")
    void changeStatusShouldAllowDeactivateWithBalance() {
        Account stored = account(1L, "1500.00");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(stored));
        when(accountRepository.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));

        AccountResponse response =
                accountService.changeStatus(1L, new AccountStatusRequest(AccountStatus.INACTIVE));

        assertThat(response.status()).isEqualTo(AccountStatus.INACTIVE);
        assertThat(response.balance()).isEqualByComparingTo("1500.00");
    }

    @Test
    @DisplayName("reactiva una cuenta eliminada")
    void changeStatusShouldRestoreDeletedAccount() {
        Account stored = account(1L, "0.00");
        stored.setStatus(AccountStatus.DELETED);
        when(accountRepository.findById(1L)).thenReturn(Optional.of(stored));
        when(accountRepository.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));

        AccountResponse response =
                accountService.changeStatus(1L, new AccountStatusRequest(AccountStatus.ACTIVE));

        assertThat(response.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    @DisplayName("pedir el estado que ya tiene no cambia nada")
    void changeStatusShouldBeIdempotent() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account(1L, "0.00")));

        AccountResponse response =
                accountService.changeStatus(1L, new AccountStatusRequest(AccountStatus.ACTIVE));

        assertThat(response.status()).isEqualTo(AccountStatus.ACTIVE);
        verify(accountRepository, never()).save(any(Account.class));
    }
}
