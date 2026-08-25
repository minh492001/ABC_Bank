package com.abc.abcbank.transaction.service;

import com.abc.abcbank.response.Response;
import com.abc.abcbank.transaction.dto.TransactionRequest;

public interface TransactionService {

    Response<?> createTransaction (TransactionRequest transactionRequest);
}
