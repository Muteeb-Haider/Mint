package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.TransferRepository;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferAttempt;
import com.mint.domain.transfer.TransferStatus;
import com.mint.infrastructure.persistence.jpa.TransferAttemptEntity;
import com.mint.infrastructure.persistence.jpa.TransferAttemptJpaRepository;
import com.mint.infrastructure.persistence.jpa.TransferEntity;
import com.mint.infrastructure.persistence.jpa.TransferJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaTransferRepositoryAdapter implements TransferRepository {

    private final TransferJpaRepository transferJpaRepository;
    private final TransferAttemptJpaRepository attemptJpaRepository;

    public JpaTransferRepositoryAdapter(TransferJpaRepository transferJpaRepository, TransferAttemptJpaRepository attemptJpaRepository) {
        this.transferJpaRepository = transferJpaRepository;
        this.attemptJpaRepository = attemptJpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Transfer> findById(UUID id) {
        return transferJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional
    public Transfer save(Transfer transfer) {
        TransferEntity entity = new TransferEntity(
                transfer.id(),
                transfer.idempotencyKey(),
                transfer.senderAccountId(),
                transfer.receiverAccountId(),
                transfer.requestedAmount().amount(),
                transfer.requestedAmount().currency().name(),
                transfer.feeAmount().amount(),
                transfer.fxQuoteId().orElse(null),
                transfer.receiveAmount().amount(),
                transfer.receiveAmount().currency().name(),
                transfer.status().name(),
                transfer.failureReason().orElse(null),
                transfer.riskDecisionId().orElse(null),
                transfer.ledgerTransactionId().orElse(null),
                transfer.createdAt(),
                transfer.updatedAt());
        return toDomain(transferJpaRepository.save(entity));
    }

    @Override
    @Transactional
    public TransferAttempt saveAttempt(TransferAttempt attempt) {
        TransferAttemptEntity entity = new TransferAttemptEntity(
                attempt.id(),
                attempt.transferId(),
                attempt.attemptNumber(),
                attempt.resultingStatus().name(),
                attempt.failureReason(),
                attempt.startedAt(),
                attempt.finishedAt());
        attemptJpaRepository.save(entity);
        return attempt;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransferAttempt> findAttempts(UUID transferId) {
        return attemptJpaRepository.findByTransferId(transferId).stream()
                .map(e -> new TransferAttempt(
                        e.getId(), e.getTransferId(), e.getAttemptNumber(), TransferStatus.valueOf(e.getResultingStatus()), e.getFailureReason(), e.getStartedAt(), e.getFinishedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Transfer> findAll() {
        return transferJpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsCompletedBetween(UUID senderAccountId, UUID receiverAccountId) {
        return transferJpaRepository.existsCompletedBetween(senderAccountId, receiverAccountId);
    }

    @Override
    @Transactional(readOnly = true)
    public int countBySenderSince(UUID senderAccountId, Instant since) {
        return (int) transferJpaRepository.countBySenderSince(senderAccountId, since);
    }

    @Override
    @Transactional(readOnly = true)
    public int countFailedBySenderSince(UUID senderAccountId, Instant since) {
        return (int) transferJpaRepository.countFailedBySenderSince(senderAccountId, since);
    }

    private Transfer toDomain(TransferEntity e) {
        Currency requestedCurrency = Currency.valueOf(e.getRequestedCurrency());
        Currency receiveCurrency = Currency.valueOf(e.getReceiveCurrency());
        return Transfer.reconstitute(
                e.getId(),
                e.getIdempotencyKey(),
                e.getSenderAccountId(),
                e.getReceiverAccountId(),
                Money.of(e.getRequestedAmount(), requestedCurrency),
                Money.of(e.getFeeAmount(), requestedCurrency),
                e.getFxQuoteId(),
                Money.of(e.getReceiveAmount(), receiveCurrency),
                TransferStatus.valueOf(e.getStatus()),
                e.getFailureReason(),
                e.getRiskDecisionId(),
                e.getLedgerTransactionId(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
