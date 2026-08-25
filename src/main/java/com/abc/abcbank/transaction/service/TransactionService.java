package com.abc.abcbank.transaction.service;

import com.abc.abcbank.response.Response;
import com.abc.abcbank.transaction.dto.TransactionDTO;
import com.abc.abcbank.transaction.dto.TransactionRequest;

import java.util.List;

public interface TransactionService {

    Response<?> createTransaction (TransactionRequest transactionRequest);
    Response<List<TransactionDTO>> getTransactionForMyAccount (String accountNumber, int page, int size);
}
