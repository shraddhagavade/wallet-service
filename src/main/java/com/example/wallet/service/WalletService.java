package com.example.wallet.service;

import com.example.wallet.domain.OperationType;
import com.example.wallet.domain.Wallet;
import com.example.wallet.dto.WalletOperationRequest;
import com.example.wallet.dto.WalletResponse;
import com.example.wallet.exception.InsufficientFundsException;
import com.example.wallet.exception.WalletNotFoundException;
import com.example.wallet.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class WalletService {

    private final WalletRepository walletRepository;

    public WalletService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Transactional
    public WalletResponse applyOperation(WalletOperationRequest request) {
        Wallet wallet = walletRepository.findByIdForUpdate(request.walletId())
                .orElseThrow(() -> new WalletNotFoundException(request.walletId()));

        BigDecimal amount = request.amount();
        if (request.operationType() == OperationType.WITHDRAW
                && wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds for wallet " + request.walletId());
        }

        if (request.operationType() == OperationType.DEPOSIT) {
            wallet.deposit(amount);
        } else {
            wallet.withdraw(amount);
        }

        return new WalletResponse(wallet.getId(), wallet.getBalance());
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(UUID walletId) {
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));
        return new WalletResponse(wallet.getId(), wallet.getBalance());
    }
}
