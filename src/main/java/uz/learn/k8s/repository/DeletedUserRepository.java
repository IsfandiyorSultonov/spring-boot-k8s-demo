package uz.learn.k8s.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import uz.learn.k8s.model.DeletedUserEntity;

public interface DeletedUserRepository extends JpaRepository<DeletedUserEntity, UUID> {
}
