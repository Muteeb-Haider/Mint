package com.mint.application.port;

import com.mint.domain.transfer.Transfer;
import com.mint.domain.transfer.TransferAttempt;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository {

    Optional<Transfer> findById(UUID id);

    Transfer save(Transfer transfer);

    TransferAttempt saveAttempt(TransferAttempt attempt);

    List<TransferAttempt> findAttempts(UUID transferId);

    List<Transfer> findAll();

    boolean existsCompletedBetween(UUID senderAccountId, UUID receiverAccountId);

    int countBySenderSince(UUID senderAccountId, Instant since);

    int countFailedBySenderSince(UUID senderAccountId, Instant since);
}
