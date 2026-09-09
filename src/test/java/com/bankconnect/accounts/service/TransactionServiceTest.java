package com.bankconnect.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankconnect.accounts.dto.MovementRequest;
import com.bankconnect.accounts.dto.TransactionResponse;
import com.bankconnect.accounts.dto.TransferRequest;
import com.bankconnect.accounts.entity.Account;
import com.bankconnect.accounts.entity.AccountStatus;
import com.bankconnect.accounts.entity.Customer;
import com.bankconnect.accounts.entity.Transaction;
import com.bankconnect.accounts.entity.TransactionType;
import com.bankconnect.accounts.exception.BusinessException;
import com.bankconnect.accounts.exception.InsufficientFundsException;
import com.bankconnect.accounts.exception.ResourceNotFoundException;
import com.bankconnect.accounts.repository.AccountRepository;
import com.bankconnect.accounts.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private TransactionService transactionService;

    private Account source;
    private Account target;

    @BeforeEach
    void setUp() {
        Customer customer = new Customer("Ana Martinez", "ana@example.com");
        ReflectionTestUtils.setField(customer, "id", 1L);

        source = new Account("ES-0001", new BigDecimal("1000.00"), customer);
        ReflectionTestUtils.setField(source, "id", 1L);

        target = new Account("ES-0002", new BigDecimal("50.00"), customer);
        ReflectionTestUtils.setField(target, "id", 2L);
    }

    private void returnSavedTransaction() {
        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("un deposito aumenta el saldo y registra el movimiento")
    void depositShouldIncreaseBalance() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        returnSavedTransaction();

        TransactionResponse response = transactionService.deposit(
                1L, new MovementRequest(new BigDecimal("250.50"), "Nomina"));

        assertThat(source.getBalance()).isEqualByComparingTo("1250.50");
        assertThat(response.type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(response.amount()).isEqualByComparingTo("250.50");
        assertThat(response.accountId()).isEqualTo(1L);
        assertThat(response.targetAccountId()).isNull();
    }

    @Test
    @DisplayName("un retiro disminuye el saldo cuando hay fondos")
    void withdrawShouldDecreaseBalance() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        returnSavedTransaction();

        TransactionResponse response = transactionService.withdraw(
                1L, new MovementRequest(new BigDecimal("400.00"), "Cajero"));

        assertThat(source.getBalance()).isEqualByComparingTo("600.00");
        assertThat(response.type()).isEqualTo(TransactionType.WITHDRAWAL);
    }

    @Test
    @DisplayName("un retiro sin fondos suficientes se rechaza y no altera el saldo")
    void withdrawShouldRejectInsufficientFunds() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));

        assertThatThrownBy(() -> transactionService.withdraw(
                1L, new MovementRequest(new BigDecimal("5000.00"), "Cajero")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(source.getBalance()).isEqualByComparingTo("1000.00");
        verify(transactionRepository, never()).save(any(Transaction.class));
    }

    @Test
    @DisplayName("una transferencia mueve el dinero de una cuenta a la otra")
    void transferShouldMoveMoney() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));
        returnSavedTransaction();

        TransactionResponse response = transactionService.transfer(
                1L, new TransferRequest(2L, new BigDecimal("300.00"), "Alquiler"));

        assertThat(source.getBalance()).isEqualByComparingTo("700.00");
        assertThat(target.getBalance()).isEqualByComparingTo("350.00");
        assertThat(response.type()).isEqualTo(TransactionType.TRANSFER);
        assertThat(response.accountId()).isEqualTo(1L);
        assertThat(response.targetAccountId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("una transferencia sin fondos no mueve dinero en ninguna cuenta")
    void transferShouldRejectInsufficientFunds() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> transactionService.transfer(
                1L, new TransferRequest(2L, new BigDecimal("9000.00"), "Alquiler")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(source.getBalance()).isEqualByComparingTo("1000.00");
        assertThat(target.getBalance()).isEqualByComparingTo("50.00");
        verify(transactionRepository, never()).save(any(Transaction.class));
    }

    @Test
    @DisplayName("no se permite transferir a la misma cuenta")
    void transferShouldRejectSameAccount() {
        assertThatThrownBy(() -> transactionService.transfer(
                1L, new TransferRequest(1L, new BigDecimal("100.00"), "Error")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("no pueden ser la misma");

        verify(accountRepository, never()).findByIdForUpdate(any());
    }

    @Test
    @DisplayName("consultar movimientos de una cuenta inexistente devuelve error de no encontrado")
    void findByAccountIdShouldThrowWhenAccountMissing() {
        when(accountRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> transactionService.findByAccountId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("una cuenta inactiva no admite ingresos")
    void depositShouldRejectInactiveAccount() {
        source.setStatus(AccountStatus.INACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));

        assertThatThrownBy(() ->
                transactionService.deposit(1L, new MovementRequest(new BigDecimal("100.00"), "Nomina")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("inactiva");

        verify(transactionRepository, never()).save(any(Transaction.class));
    }

    @Test
    @DisplayName("una cuenta eliminada no admite retiros")
    void withdrawShouldRejectDeletedAccount() {
        source.setStatus(AccountStatus.DELETED);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));

        assertThatThrownBy(() ->
                transactionService.withdraw(1L, new MovementRequest(new BigDecimal("100.00"), "Cajero")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("eliminada");

        verify(transactionRepository, never()).save(any(Transaction.class));
    }

    @Test
    @DisplayName("no se puede transferir a una cuenta inactiva")
    void transferShouldRejectInactiveTarget() {
        target.setStatus(AccountStatus.INACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() ->
                transactionService.transfer(1L, new TransferRequest(2L, new BigDecimal("100.00"), "Alquiler")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("inactiva");

        verify(transactionRepository, never()).save(any(Transaction.class));
    }
}
