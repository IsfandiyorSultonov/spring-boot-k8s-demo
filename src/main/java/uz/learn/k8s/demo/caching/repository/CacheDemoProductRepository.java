package uz.learn.k8s.demo.caching.repository;

import jakarta.persistence.QueryHint;
import java.util.List;
import java.util.UUID;
import org.hibernate.jpa.HibernateHints;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.QueryHints;
import uz.learn.k8s.demo.caching.model.CacheDemoProductEntity;

public interface CacheDemoProductRepository extends JpaRepository<CacheDemoProductEntity, UUID> {

    @QueryHints(@QueryHint(name = HibernateHints.HINT_CACHEABLE, value = "true"))
    List<CacheDemoProductEntity> findByCategory(String category);
}
