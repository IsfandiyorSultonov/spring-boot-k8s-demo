package uz.learn.k8s.demo.transactional.repository;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.learn.k8s.demo.transactional.model.DemoAccountEntity;

public interface DemoAccountRepository extends JpaRepository<DemoAccountEntity, UUID> {

    boolean existsByLabelAndOwnerName(String label, String ownerName);

    @Query("select account.balance from DemoAccountEntity account where account.id = :id")
    BigDecimal findBalanceById(@Param("id") UUID id);
}
