package uz.learn.k8s.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import uz.learn.k8s.model.UserEntity;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);
}
