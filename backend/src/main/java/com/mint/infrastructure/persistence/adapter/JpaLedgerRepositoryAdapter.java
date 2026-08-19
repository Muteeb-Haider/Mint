package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.LedgerRepository;
import com.mint.domain.ledger.LedgerEntry;
import com.mint.domain.ledger.LedgerTransaction;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.infrastructure.persistence.jpa.LedgerEntryEntity;
import com.mint.infrastructure.persistence.jpa.LedgerEntryJpaRepository;
import com.mint.infrastructure.persistence.jpa.LedgerTransactionEntity;
import com.mint.infrastructure.persistence.jpa.LedgerTransactionJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Implements {@link LedgerRepository}. {@link #append} persists the
 * transaction row and every entry row in a single {@code @Transactional}
 * method, so the write is all-or-nothing at the database level — a crash
 * mid-append can never leave a partial, unbalanced set of entries visible
 * to another reader.
 */
@Repository
public class JpaLedgerRepositoryAdapter implements LedgerRepository {

    private final LedgerTransactionJpaRepository transactionRepository;
    private final LedgerEntryJpaRepository entryRepository;

    public JpaLedgerRepositoryAdapter(LedgerTransactionJpaRepository transactionRepository, LedgerEntryJpaRepository entryRepository) {
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
    }

    @Override
    @Transactional
    public void append(LedgerTransaction transaction) {
        transactionRepository.save(new LedgerTransactionEntity(
                transaction.id(), transaction.type().name(), transaction.reference(), transaction.reversalOfTransactionId(), transaction.postedAt()));
        for (LedgerEntry entry : transaction.entries()) {
            entryRepository.save(new LedgerEntryEntity(
                    entry.id(),
                    entry.ledgerTransactionId(),
                    entry.accountId(),
                    entry.amount().currency().name(),
                    entry.amount().amount(),
                    entry.postedAt()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Money recomputeBalance(UUID accountId, Currency currency) {
        BigDecimal sum = entryRepository.sumAmountByAccountIdAndCurrency(accountId, currency.name());
        return Money.of(sum, currency);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntry> findEntriesByAccount(UUID accountId) {
        return entryRepository.findByAccountIdOrderByPostedAtAsc(accountId).stream()
                .map(e -> new LedgerEntry(
                        e.getId(), e.getLedgerTransactionId(), e.getAccountId(), Money.of(e.getAmount(), Currency.valueOf(e.getCurrency())), e.getPostedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerTransaction> findAll() {
        List<LedgerTransactionEntity> transactions = transactionRepository.findAll();
        Map<UUID, List<LedgerEntryEntity>> entriesByTransaction =
                entryRepository.findAll().stream().collect(Collectors.groupingBy(LedgerEntryEntity::getLedgerTransactionId));
        return transactions.stream().map(tx -> toDomain(tx, entriesByTransaction.getOrDefault(tx.getId(), List.of()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long countEntries() {
        return entryRepository.count();
    }

    private LedgerTransaction toDomain(LedgerTransactionEntity tx, List<LedgerEntryEntity> entries) {
        List<LedgerEntry> domainEntries = entries.stream()
                .map(e -> new LedgerEntry(
                        e.getId(), e.getLedgerTransactionId(), e.getAccountId(), Money.of(e.getAmount(), Currency.valueOf(e.getCurrency())), e.getPostedAt()))
                .toList();
        return LedgerTransaction.reconstitute(
                tx.getId(),
                com.mint.domain.ledger.LedgerTransactionType.valueOf(tx.getType()),
                tx.getReference(),
                tx.getReversalOfTransactionId(),
                tx.getPostedAt(),
                domainEntries);
    }
}
