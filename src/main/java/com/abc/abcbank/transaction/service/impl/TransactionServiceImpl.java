package com.abc.abcbank.transaction.service.impl;

import com.abc.abcbank.account.entity.Account;
import com.abc.abcbank.account.repo.AccountRepository;
import com.abc.abcbank.auth_users.entity.User;
import com.abc.abcbank.auth_users.service.UserService;
import com.abc.abcbank.enums.TransactionStatus;
import com.abc.abcbank.enums.TransactionType;
import com.abc.abcbank.exceptions.BadRequestException;
import com.abc.abcbank.exceptions.InsufficientBalanceException;
import com.abc.abcbank.exceptions.InvalidTransactionException;
import com.abc.abcbank.exceptions.NotFoundException;
import com.abc.abcbank.notification.dto.NotificationDTO;
import com.abc.abcbank.notification.service.NotificationService;
import com.abc.abcbank.response.Response;
import com.abc.abcbank.transaction.dto.TransactionDTO;
import com.abc.abcbank.transaction.dto.TransactionRequest;
import com.abc.abcbank.transaction.entity.Transaction;
import com.abc.abcbank.transaction.repo.TransactionRepo;
import com.abc.abcbank.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepo transactionRepo;
    private final AccountRepository accountRepository;
    private final NotificationService notificationService;
    private final UserService userService;
    private final ModelMapper modelMapper;

    @Override
    @Transactional
    public Response<?> createTransaction(TransactionRequest transactionRequest) {
        Transaction transaction = new Transaction();
        transaction.setTransactionType(transactionRequest.getTransactionType());
        transaction.setAmount(transactionRequest.getAmount());
        transaction.setDescription(transactionRequest.getDescription());

        switch (transactionRequest.getTransactionType()) {
            case DEPOSIT -> handleDeposit(transactionRequest, transaction);
            case WITHDRAWAL -> handleWithdrawal(transactionRequest, transaction);
            case TRANSFER -> handleTransfer(transactionRequest, transaction);
            default -> throw new InvalidTransactionException("Invalid transaction type");
        }

        transaction.setStatus(TransactionStatus.SUCCESS);
        Transaction savedTransaction = transactionRepo.save(transaction);

        // send notification to user's email
        sendTransactionNotifications(savedTransaction);

        return Response.builder()
                .statusCode(200)
                .message("Transaction successful")
                .build();
    }

    @Override
    public Response<List<TransactionDTO>> getTransactionForMyAccount(String accountNumber, int page, int size) {
        User user = userService.getCurrentLoggedInUser();
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new NotFoundException("Account not found"));

        // Check if account belongs to user or not
        if (!account.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Account doesn't belong to user");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by("transactionDate").descending());
        Page<Transaction> transactions = transactionRepo.findByAccount_AccountNumber(accountNumber, pageable);

        List<TransactionDTO> transactionDTOS = transactions.getContent()
                .stream()
                .map(transaction -> modelMapper.map(transaction, TransactionDTO.class))
                .toList();

        return Response.<List<TransactionDTO>>builder()
                .statusCode(HttpStatus.OK.value())
                .message("Transactions retrieved")
                .data(transactionDTOS)
                .meta(Map.of(
                        "currentPage", transactions.getNumber(),
                        "totalItems", transactions.getTotalElements(),
                        "totalPages", transactions.getTotalPages(),
                        "pageSize", transactions.getSize()
                ))
                .build();
    }

    private void handleDeposit (TransactionRequest request, Transaction transaction) {
        Account account = accountRepository.findByAccountNumber(request.getAccountNumber())
                .orElseThrow(() -> new NotFoundException("Account Not Found"));
        account.setBalance(account.getBalance().add(request.getAmount()));
        transaction.setAccount(account);
        accountRepository.save(account);
    }

    private void handleWithdrawal (TransactionRequest request, Transaction transaction) {
        Account account = accountRepository.findByAccountNumber(request.getAccountNumber())
                .orElseThrow(() -> new NotFoundException("Account Not Found"));
        if (account.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }
        account.setBalance(account.getBalance().subtract(request.getAmount()));
        transaction.setAccount(account);
        accountRepository.save(account);
    }

    private void handleTransfer (TransactionRequest request, Transaction transaction) {
        Account sourceAccount = accountRepository.findByAccountNumber(request.getAccountNumber())
                .orElseThrow(() -> new NotFoundException("Account Not Found"));
        Account destinationAccount = accountRepository.findByAccountNumber(request.getDestinationAccountNumber())
                .orElseThrow(() -> new NotFoundException("Destination Account Not Found"));

        if (sourceAccount.getBalance().compareTo(request.getAmount()) < 0){
            throw new InsufficientBalanceException("Insufficient balance in source account");
        }

        // Subtract from source account
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(request.getAmount()));
        accountRepository.save(sourceAccount);

        // Add to destination account
        destinationAccount.setBalance(destinationAccount.getBalance().add(request.getAmount()));
        accountRepository.save(destinationAccount);

        transaction.setAccount(sourceAccount);
        transaction.setSourceAccount(sourceAccount.getAccountNumber());
        transaction.setDestinationAccount(destinationAccount.getAccountNumber());
    }

    private void sendTransactionNotifications (Transaction transaction) {
        User user = transaction.getAccount().getUser();
        String subject;
        String template;

        Map<String, Object> templateVariables = new HashMap<>();
        templateVariables.put("name", user.getFirstName());
        templateVariables.put("amount", transaction.getAmount());
        templateVariables.put("accountNumber", transaction.getAccount().getAccountNumber());
        templateVariables.put("date", transaction.getTransactionDate());
        templateVariables.put("balance", transaction.getAccount().getBalance());

        if (transaction.getTransactionType() == TransactionType.DEPOSIT) {
            subject = "Credit Alert";
            template = "credit-alert";

            NotificationDTO email = NotificationDTO.builder()
                    .recipient(user.getEmail())
                    .subject(subject)
                    .templateName(template)
                    .templateVariables(templateVariables)
                    .build();
            notificationService.sendEmail(email, user);
        }
        else if (transaction.getTransactionType() == TransactionType.WITHDRAWAL) {
            subject = "Debit Alert";
            template = "debit-alert";

            NotificationDTO email = NotificationDTO.builder()
                    .recipient(user.getEmail())
                    .subject(subject)
                    .templateName(template)
                    .templateVariables(templateVariables)
                    .build();
            notificationService.sendEmail(email, user);
        }
        else if (transaction.getTransactionType() == TransactionType.TRANSFER) {
            subject = "Debit Alert";
            template = "debit-alert";

            NotificationDTO email = NotificationDTO.builder()
                    .recipient(user.getEmail())
                    .subject(subject)
                    .templateName(template)
                    .templateVariables(templateVariables)
                    .build();
            notificationService.sendEmail(email, user);

            // Receiver credit alert
            Account destination = accountRepository.findByAccountNumber(transaction.getDestinationAccount())
                    .orElseThrow(() -> new NotFoundException("Destination account not found"));
            User receiver = destination.getUser();

            Map<String, Object> receiverVars = new HashMap<>();
            receiverVars.put("name", receiver.getFirstName());
            receiverVars.put("amount", transaction.getAmount());
            receiverVars.put("accountNumber", destination.getAccountNumber());
            receiverVars.put("date", transaction.getTransactionDate());
            receiverVars.put("balance", destination.getBalance());

            NotificationDTO receiverEmail = NotificationDTO.builder()
                    .recipient(receiver.getEmail())
                    .subject("Credit Alert")
                    .templateName("credit-alert")
                    .templateVariables(receiverVars)
                    .build();
//            notificationService.sendEmail(receiverEmail, user);
            notificationService.sendEmail(receiverEmail, receiver);
        }
    }
}
