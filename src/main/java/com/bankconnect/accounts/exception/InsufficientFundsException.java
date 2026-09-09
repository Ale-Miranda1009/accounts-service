package com.bankconnect.accounts.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends BusinessException {

    public InsufficientFundsException(Long accountId, BigDecimal balance, BigDecimal amount) {
        super("Saldo insuficiente en la cuenta " + accountId
                + ". Saldo actual: " + balance + ", importe solicitado: " + amount);
    }
}
