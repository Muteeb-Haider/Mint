package com.mint.infrastructure.persistence.adapter;

import com.mint.application.port.AccountRepository;
import com.mint.application.port.OptimisticLockConflictException;
import com.mint.domain.account.Account;
import com.mint.domain.account.AccountStatus;
import com.mint.domain.account.AccountType;
import com.mint.domain.money.Currency;
import com.mint.domain.money.Money;
import com.mint.infrastructure.persistence.jpa.AccountEntity;
import com.mint.infrastructure.persistence.jpa.AccountJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Implements {@link AccountRepository} against Postgres via Spring Data
 * JPA. {@link #save} performs an explicit {@code UPDATE ... WHERE version =
 * ?} (see {@code AccountJpaRepository#updateIfVersionMatches}) rather than
 * relying on Hibernate's automatic {@code @Version} dirty-checking — the
 * {@code AccountEntity} still carries {@code @Version} for defense in
 * depth, but the adapter's own compare-and-swap is the mechanism the port
 * contract actually depends on, avoiding a known gotcha where a primitive
 * {@code @Version} field combined with a manually-assigned (non-generated)
 * id can make Hibernate misjudge a "save" as an insert.
 */
@Repository
public class JpaAccountRepositoryAdapter implements AccountRepository {

    private final AccountJpaRepository jpaRepository;

    public JpaAccountRepositoryAdapter(AccountJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Account> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional
    public Account save(Account account) {
        long expectedPriorVersion = account.version() - 1;
        int rowsUpdated = jpaRepository.updateIfVersionMatches(
                account.id(), account.balance().amount(), account.status().name(), expectedPriorVersion);
        if (rowsUpdated == 0) {
            throw new OptimisticLockConflictException(account.id(), expectedPriorVersion);
        }
        return findById(account.id()).orElseThrow();
    }

    @Override
    @Transactional
    public Account insert(Account account) {
        AccountEntity entity = new AccountEntity(
                account.id(),
                account.ownerId(),
                account.type().name(),
                account.currency().name(),
                account.status().name(),
                account.balance().amount(),
                account.version(),
                account.createdAt());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> findAll() {
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    private Account toDomain(AccountEntity entity) {
        Currency currency = Currency.valueOf(entity.getCurrency());
        return Account.reconstitute(
                entity.getId(),
                entity.getOwnerId(),
                AccountType.valueOf(entity.getType()),
                currency,
                AccountStatus.valueOf(entity.getStatus()),
                Money.of(entity.getBalance(), currency),
                entity.getVersion(),
                entity.getCreatedAt());
    }
}
