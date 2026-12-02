package uz.learn.k8s.demo.transactional.service.impl;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import uz.learn.k8s.demo.transactional.model.DemoAccountEntity;
import uz.learn.k8s.demo.transactional.repository.DemoAccountRepository;

/**
 * A separate Spring bean (not the same class as {@link TransactionalDemoServiceImpl})
 * so that calls into it always go through the Spring AOP transaction proxy — the
 * propagation and rollback-only demos need that to be true to show real behaviour.
 */
@Service
@RequiredArgsConstructor
public class TransactionalDemoCollaborator {

    private final DemoAccountRepository demoAccountRepository;

    @Transactional
    public void saveWithRequired(String label, String ownerName) {
        demoAccountRepository.save(account(label, ownerName));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveWithRequiresNew(String label, String ownerName) {
        demoAccountRepository.save(account(label, ownerName));
    }

    @Transactional
    public void saveThenFail(String label, String ownerName) {
        demoAccountRepository.save(account(label, ownerName));
        throw new IllegalStateException("Simulated failure inside collaborator.saveThenFail");
    }

    private DemoAccountEntity account(String label, String ownerName) {
        return DemoAccountEntity.builder()
                .label(label)
                .ownerName(ownerName)
                .balance(BigDecimal.TEN)
                .build();
    }
}
