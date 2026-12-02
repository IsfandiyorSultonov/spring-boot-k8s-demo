package uz.learn.k8s.demo.transactional.model;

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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Scratch entity for the {@code @Transactional} interview-prep sandbox
 * (see {@code docs/transactional-interview-prep.md}). Not part of the real User CRUD
 * domain — safe to delete this class, its repository, service, controller and the
 * {@code demo_accounts} migration together if the sandbox is no longer needed.
 */
@Entity
@Table(name = "demo_accounts")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemoAccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String label;

    @Column(nullable = false, length = 255)
    private String ownerName;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
