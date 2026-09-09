package com.bankconnect.accounts.repository;

import com.bankconnect.accounts.entity.Transaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByAccountIdOrTargetAccountIdOrderByCreatedAtDesc(Long accountId,
                                                                          Long targetAccountId);
}
