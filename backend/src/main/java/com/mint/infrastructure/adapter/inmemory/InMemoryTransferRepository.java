package com.mint.infrastructure.adapter.inmemory;

import com.mint.application.port.TransferRepository;
import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferAttempt;
import com.mint.domain.transfer.TransferStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryTransferRepository implements TransferRepository {

    private final ConcurrentHashMap<UUID, Transfer> transfers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<TransferAttempt>> attempts = new ConcurrentHashMap<>();

    @Override
    public Optional<Transfer> findById(UUID id) {
        return Optional.ofNullable(transfers.get(id));
    }

    @Override
    public Transfer save(Transfer transfer) {
        transfers.put(transfer.id(), transfer);
        return transfer;
    }

    @Override
    public TransferAttempt saveAttempt(TransferAttempt attempt) {
        attempts.computeIfAbsent(attempt.transferId(), k -> new CopyOnWriteArrayList<>()).add(attempt);
        return attempt;
    }

    @Override
    public List<TransferAttempt> findAttempts(UUID transferId) {
        return List.copyOf(attempts.getOrDefault(transferId, new CopyOnWriteArrayList<>()));
    }

    @Override
    public List<Transfer> findAll() {
        return List.copyOf(transfers.values());
    }

    @Override
    public boolean existsCompletedBetween(UUID senderAccountId, UUID receiverAccountId) {
        return transfers.values().stream()
                .anyMatch(t -> t.senderAccountId().equals(senderAccountId)
                        && t.receiverAccountId().equals(receiverAccountId)
                        && t.status() == TransferStatus.COMPLETED);
    }

    @Override
    public int countBySenderSince(UUID senderAccountId, Instant since) {
        return (int) transfers.values().stream()
                .filter(t -> t.senderAccountId().equals(senderAccountId) && !t.createdAt().isBefore(since))
                .count();
    }

    @Override
    public int countFailedBySenderSince(UUID senderAccountId, Instant since) {
        return (int) transfers.values().stream()
                .filter(t -> t.senderAccountId().equals(senderAccountId)
                        && t.status() == TransferStatus.FAILED
                        && !t.updatedAt().isBefore(since))
                .count();
    }
}
