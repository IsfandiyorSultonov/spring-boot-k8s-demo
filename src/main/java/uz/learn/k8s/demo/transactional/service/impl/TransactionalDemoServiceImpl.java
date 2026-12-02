package uz.learn.k8s.demo.transactional.service.impl;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.learn.k8s.demo.transactional.dto.TransactionalDemoResult;
import uz.learn.k8s.demo.transactional.exception.DemoCheckedException;
import uz.learn.k8s.demo.transactional.model.DemoAccountEntity;
import uz.learn.k8s.demo.transactional.repository.DemoAccountRepository;
import uz.learn.k8s.demo.transactional.service.TransactionalDemoService;

/**
 * Scratch service backing the {@code @Transactional} interview-prep sandbox — see
 * {@code docs/transactional-interview-prep.md} for the question/answer for each method
 * here. Not part of the real User CRUD domain.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionalDemoServiceImpl implements TransactionalDemoService {

    private final DemoAccountRepository demoAccountRepository;
    private final TransactionalDemoCollaborator collaborator;

    @Override
    @Transactional
    public UUID seedAccount(String label, String ownerName) {
        DemoAccountEntity saved = demoAccountRepository.save(DemoAccountEntity.builder()
                .label(label)
                .ownerName(ownerName)
                .balance(BigDecimal.ZERO)
                .build());
        return saved.getId();
    }

    // Q: what does @Transactional(readOnly = true) actually do?
    @Override
    @Transactional(readOnly = true)
    public TransactionalDemoResult readOnlyMutationIsDropped(UUID accountId) {
        DemoAccountEntity account = demoAccountRepository.findById(accountId).orElseThrow();
        account.setBalance(new BigDecimal("999.00"));
        // no explicit save() call - relying on dirty checking, same as the writable version below
        BigDecimal afterCommit = demoAccountRepository.findBalanceById(accountId);
        boolean persisted = afterCommit.compareTo(new BigDecimal("999.00")) == 0;
        return new TransactionalDemoResult("readonly-mutation", persisted,
                ("balance after commit = %s (readOnly=true puts Hibernate in a non-flushing mode, "
                        + "so the setter change is never written back, even though the entity was loaded "
                        + "in this very transaction)").formatted(afterCommit));
    }

    // Contrast for the question above: the same mutate-without-save pattern, but writable.
    @Override
    @Transactional
    public TransactionalDemoResult writableMutationIsPersisted(UUID accountId) {
        DemoAccountEntity account = demoAccountRepository.findById(accountId).orElseThrow();
        account.setBalance(new BigDecimal("999.00"));
        BigDecimal afterCommit = demoAccountRepository.findBalanceById(accountId);
        boolean persisted = afterCommit.compareTo(new BigDecimal("999.00")) == 0;
        return new TransactionalDemoResult("writable-mutation", persisted,
                ("balance after commit = %s (default read-write transaction: Hibernate's dirty checking "
                        + "auto-flushes the setter change at commit, no explicit save() needed)").formatted(afterCommit));
    }

    // Q: checked vs unchecked exception rollback rules
    @Override
    @Transactional
    public TransactionalDemoResult checkedExceptionDoesNotRollBack(String ownerName) throws DemoCheckedException {
        demoAccountRepository.save(account("checked-exception", ownerName));
        throw new DemoCheckedException("Simulated checked failure after save");
    }

    @Override
    @Transactional
    public TransactionalDemoResult uncheckedExceptionRollsBack(String ownerName) {
        demoAccountRepository.save(account("unchecked-exception", ownerName));
        throw new IllegalStateException("Simulated unchecked failure after save");
    }

    // Q: propagation REQUIRED vs REQUIRES_NEW
    @Override
    @Transactional
    public TransactionalDemoResult propagationRequiredRollsBackTogether(String ownerName) {
        collaborator.saveWithRequired("propagation-required", ownerName);
        throw new RuntimeException("Outer failure after a REQUIRED (same-transaction) inner save");
    }

    @Override
    @Transactional
    public TransactionalDemoResult propagationRequiresNewSurvivesOuterRollback(String ownerName) {
        collaborator.saveWithRequiresNew("propagation-requires-new", ownerName);
        throw new RuntimeException("Outer failure after a REQUIRES_NEW (independent-transaction) inner save");
    }

    // Q: self-invocation bypasses the Spring proxy
    @Override
    @Transactional
    public void saveAndFailTransactional(String ownerName, String label) {
        demoAccountRepository.save(account(label, ownerName));
        throw new RuntimeException("Simulated failure inside a @Transactional method");
    }

    @Override
    public TransactionalDemoResult selfInvocationBypassesProxy(String ownerName) {
        try {
            // calling "this.saveAndFailTransactional(...)" (or just the bare method name, same
            // thing) never goes through the Spring AOP proxy, so @Transactional on that method
            // has zero effect here - the insert runs in autocommit, outside any transaction.
            this.saveAndFailTransactional(ownerName, "self-invocation");
        } catch (RuntimeException ex) {
            log.info("Caught expected exception from self-invoked call: {}", ex.getMessage());
        }
        boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("self-invocation", ownerName);
        return new TransactionalDemoResult("self-invocation", persisted,
                persisted
                        ? "Row WAS persisted despite the exception: self-invocation bypassed the proxy, "
                                + "so @Transactional on saveAndFailTransactional never applied."
                        : "Unexpected: row was not persisted.");
    }

    // Q: @Transactional on a private method is silently ignored
    @Override
    public TransactionalDemoResult privateMethodIsSilentlyIgnored(String ownerName) {
        try {
            invokePrivateTransactionalSave(ownerName);
        } catch (RuntimeException ex) {
            log.info("Caught expected exception from private method call: {}", ex.getMessage());
        }
        boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("private-method", ownerName);
        return new TransactionalDemoResult("private-method", persisted,
                persisted
                        ? "Row WAS persisted despite the exception: Spring can only proxy public methods "
                                + "reachable from outside the class, so @Transactional on a private method "
                                + "is silently ignored at proxy-creation time."
                        : "Unexpected: row was not persisted.");
    }

    private void invokePrivateTransactionalSave(String ownerName) {
        doSaveAndFail(ownerName);
    }

    @Transactional
    private void doSaveAndFail(String ownerName) {
        demoAccountRepository.save(account("private-method", ownerName));
        throw new RuntimeException("Simulated failure inside a private @Transactional method");
    }

    // Q: transaction marked rollback-only after an inner exception, even if the outer catches it
    @Override
    @Transactional
    public TransactionalDemoResult unexpectedRollbackAfterOuterCatchesInner(String ownerName) {
        try {
            collaborator.saveThenFail("rollback-only-inner", ownerName);
        } catch (RuntimeException ex) {
            log.info("Outer caught inner exception and is trying to continue: {}", ex.getMessage());
        }
        demoAccountRepository.save(account("rollback-only-outer", ownerName));
        // If we reach this point and commit succeeds, no UnexpectedRollbackException was thrown.
        return new TransactionalDemoResult("rollback-only", true,
                "Commit succeeded - no UnexpectedRollbackException was thrown (unexpected for this demo).");
    }

    private DemoAccountEntity account(String label, String ownerName) {
        return DemoAccountEntity.builder()
                .label(label)
                .ownerName(ownerName)
                .balance(BigDecimal.TEN)
                .build();
    }
}
