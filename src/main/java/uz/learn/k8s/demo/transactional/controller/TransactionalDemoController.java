package uz.learn.k8s.demo.transactional.controller;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.learn.k8s.demo.transactional.dto.TransactionalDemoResult;
import uz.learn.k8s.demo.transactional.exception.DemoCheckedException;
import uz.learn.k8s.demo.transactional.repository.DemoAccountRepository;
import uz.learn.k8s.demo.transactional.service.TransactionalDemoService;

/**
 * Learning sandbox for {@code @Transactional} interview prep - see
 * {@code docs/transactional-interview-prep.md} for the question and expected answer
 * behind each endpoint below. This whole {@code uz.learn.k8s.demo} package, plus the
 * {@code demo_accounts} migration, can be deleted without touching the real User CRUD
 * code; nothing outside this package depends on it.
 */
@RestController
@RequestMapping("/api/v1/demo/transactional")
@RequiredArgsConstructor
public class TransactionalDemoController {

    private final TransactionalDemoService transactionalDemoService;
    private final DemoAccountRepository demoAccountRepository;

    @PostMapping("/readonly-mutation")
    public ResponseEntity<TransactionalDemoResult> readOnlyMutation() {
        UUID accountId = transactionalDemoService.seedAccount("readonly-mutation-seed", UUID.randomUUID().toString());
        return ResponseEntity.ok(transactionalDemoService.readOnlyMutationIsDropped(accountId));
    }

    @PostMapping("/writable-mutation")
    public ResponseEntity<TransactionalDemoResult> writableMutation() {
        UUID accountId = transactionalDemoService.seedAccount("writable-mutation-seed", UUID.randomUUID().toString());
        return ResponseEntity.ok(transactionalDemoService.writableMutationIsPersisted(accountId));
    }

    @PostMapping("/checked-exception")
    public ResponseEntity<TransactionalDemoResult> checkedException() {
        String ownerName = UUID.randomUUID().toString();
        try {
            transactionalDemoService.checkedExceptionDoesNotRollBack(ownerName);
        } catch (DemoCheckedException ex) {
            boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("checked-exception", ownerName);
            return ResponseEntity.ok(new TransactionalDemoResult("checked-exception", persisted,
                    ("Caught checked %s after the save. persisted=%s - a checked exception does NOT trigger "
                            + "Spring's default rollback rule, so the transaction committed.").formatted(
                                    ex.getClass().getSimpleName(), persisted)));
        }
        return ResponseEntity.ok(new TransactionalDemoResult("checked-exception", false, "Unexpected: no exception thrown."));
    }

    @PostMapping("/unchecked-exception")
    public ResponseEntity<TransactionalDemoResult> uncheckedException() {
        String ownerName = UUID.randomUUID().toString();
        try {
            transactionalDemoService.uncheckedExceptionRollsBack(ownerName);
        } catch (IllegalStateException ex) {
            boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("unchecked-exception", ownerName);
            return ResponseEntity.ok(new TransactionalDemoResult("unchecked-exception", persisted,
                    ("Caught unchecked %s after the save. persisted=%s - an unchecked exception DOES trigger "
                            + "Spring's default rollback rule.").formatted(ex.getClass().getSimpleName(), persisted)));
        }
        return ResponseEntity.ok(new TransactionalDemoResult("unchecked-exception", false, "Unexpected: no exception thrown."));
    }

    @PostMapping("/propagation/required")
    public ResponseEntity<TransactionalDemoResult> propagationRequired() {
        String ownerName = UUID.randomUUID().toString();
        try {
            transactionalDemoService.propagationRequiredRollsBackTogether(ownerName);
        } catch (RuntimeException ex) {
            boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("propagation-required", ownerName);
            return ResponseEntity.ok(new TransactionalDemoResult("propagation-required", persisted,
                    ("persisted=%s - REQUIRED makes the inner save join the outer transaction, so the outer "
                            + "method's failure rolls both back together.").formatted(persisted)));
        }
        return ResponseEntity.ok(new TransactionalDemoResult("propagation-required", false, "Unexpected: no exception thrown."));
    }

    @PostMapping("/propagation/requires-new")
    public ResponseEntity<TransactionalDemoResult> propagationRequiresNew() {
        String ownerName = UUID.randomUUID().toString();
        try {
            transactionalDemoService.propagationRequiresNewSurvivesOuterRollback(ownerName);
        } catch (RuntimeException ex) {
            boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("propagation-requires-new", ownerName);
            return ResponseEntity.ok(new TransactionalDemoResult("propagation-requires-new", persisted,
                    ("persisted=%s - REQUIRES_NEW suspends the outer transaction and commits the inner save "
                            + "independently, so it survives the outer method's later failure.").formatted(persisted)));
        }
        return ResponseEntity.ok(new TransactionalDemoResult("propagation-requires-new", false, "Unexpected: no exception thrown."));
    }

    @PostMapping("/self-invocation")
    public ResponseEntity<TransactionalDemoResult> selfInvocation() {
        String ownerName = UUID.randomUUID().toString();
        return ResponseEntity.ok(transactionalDemoService.selfInvocationBypassesProxy(ownerName));
    }

    @PostMapping("/proxy-invocation")
    public ResponseEntity<TransactionalDemoResult> proxyInvocation() {
        String ownerName = UUID.randomUUID().toString();
        try {
            transactionalDemoService.saveAndFailTransactional(ownerName, "proxy-invocation");
        } catch (RuntimeException ex) {
            boolean persisted = demoAccountRepository.existsByLabelAndOwnerName("proxy-invocation", ownerName);
            return ResponseEntity.ok(new TransactionalDemoResult("proxy-invocation", persisted,
                    ("persisted=%s - called through the injected bean this time, so the Spring proxy applied "
                            + "@Transactional and correctly rolled the save back.").formatted(persisted)));
        }
        return ResponseEntity.ok(new TransactionalDemoResult("proxy-invocation", false, "Unexpected: no exception thrown."));
    }

    @PostMapping("/private-method")
    public ResponseEntity<TransactionalDemoResult> privateMethod() {
        String ownerName = UUID.randomUUID().toString();
        return ResponseEntity.ok(transactionalDemoService.privateMethodIsSilentlyIgnored(ownerName));
    }

    @PostMapping("/rollback-only")
    public ResponseEntity<TransactionalDemoResult> rollbackOnly() {
        String ownerName = UUID.randomUUID().toString();
        try {
            TransactionalDemoResult result = transactionalDemoService.unexpectedRollbackAfterOuterCatchesInner(ownerName);
            return ResponseEntity.ok(result);
        } catch (UnexpectedRollbackException ex) {
            boolean innerPersisted = demoAccountRepository.existsByLabelAndOwnerName("rollback-only-inner", ownerName);
            boolean outerPersisted = demoAccountRepository.existsByLabelAndOwnerName("rollback-only-outer", ownerName);
            return ResponseEntity.ok(new TransactionalDemoResult("rollback-only", false,
                    ("Caught %s even though the outer method caught the inner exception and tried to continue. "
                            + "innerPersisted=%s outerPersisted=%s - the inner @Transactional method marked the "
                            + "shared transaction rollback-only before rethrowing, so the outer commit failed too.")
                                    .formatted(ex.getClass().getSimpleName(), innerPersisted, outerPersisted)));
        }
    }
}
