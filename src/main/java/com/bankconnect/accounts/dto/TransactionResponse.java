package com.bankconnect.accounts.dto;

import com.bankconnect.accounts.entity.Transaction;
import com.bankconnect.accounts.entity.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        TransactionType type,
        BigDecimal amount,
        String description,
        Long accountId,
        Long targetAccountId,
        LocalDateTime createdAt
) {
    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getDescription(),
                transaction.getAccount().getId(),
                transaction.getTargetAccount() != null ? transaction.getTargetAccount().getId() : null,
                transaction.getCreatedAt()
        );
    }
}
