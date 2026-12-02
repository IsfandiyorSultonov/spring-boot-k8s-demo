package uz.learn.k8s.demo.transactional.service;

import java.util.UUID;
import uz.learn.k8s.demo.transactional.dto.TransactionalDemoResult;
import uz.learn.k8s.demo.transactional.exception.DemoCheckedException;

public interface TransactionalDemoService {

    UUID seedAccount(String label, String ownerName);

    TransactionalDemoResult readOnlyMutationIsDropped(UUID accountId);

    TransactionalDemoResult writableMutationIsPersisted(UUID accountId);

    TransactionalDemoResult checkedExceptionDoesNotRollBack(String ownerName) throws DemoCheckedException;

    TransactionalDemoResult uncheckedExceptionRollsBack(String ownerName);

    TransactionalDemoResult propagationRequiredRollsBackTogether(String ownerName);

    TransactionalDemoResult propagationRequiresNewSurvivesOuterRollback(String ownerName);

    void saveAndFailTransactional(String ownerName, String label);

    TransactionalDemoResult selfInvocationBypassesProxy(String ownerName);

    TransactionalDemoResult privateMethodIsSilentlyIgnored(String ownerName);

    TransactionalDemoResult unexpectedRollbackAfterOuterCatchesInner(String ownerName);
}
