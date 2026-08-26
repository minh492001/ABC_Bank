package com.abc.abcbank.audit_dashboard.service;

import com.abc.abcbank.account.dto.AccountDTO;
import com.abc.abcbank.auth_users.dto.UserDTO;
import com.abc.abcbank.transaction.dto.TransactionDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AuditorService {

    Map<String, Long> getSystemTotals();
    Optional<UserDTO> findUserByEmail(String email);
    Optional<AccountDTO> findAccountDetailsByAccountNumber(String accountNumber);
    List<TransactionDTO> findTransactionsByAccountNumber(String accountNumber);
    Optional<TransactionDTO> findTransactionById(Long transactionId);
}
