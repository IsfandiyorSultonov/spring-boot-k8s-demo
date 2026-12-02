package uz.learn.k8s.demo.caching.model;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Scratch entity for the Hibernate caching interview-prep sandbox (see
 * {@code docs/hibernate-caching-interview-prep.md}). {@code @Cacheable} + the Hibernate-specific
 * {@code @Cache} annotation are what opt this entity into the L2 (second-level) cache - without
 * both, only the always-on L1 (session) cache would apply. Not part of the real User CRUD
 * domain - safe to delete this class, its repository, service, controller and the
 * {@code demo_cache_products} migration together if the sandbox is no longer needed.
 */
@Entity
@Table(name = "demo_cache_products")
@EntityListeners(AuditingEntityListener.class)
@Cacheable
@Cache(usage = CacheConcurrencyStrategy.READ_WRITE, region = "cacheDemoProduct")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheDemoProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
