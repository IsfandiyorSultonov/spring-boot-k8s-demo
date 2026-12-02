package uz.learn.k8s;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import uz.learn.k8s.dto.request.UserRequest;
import uz.learn.k8s.dto.response.UserResponse;
import uz.learn.k8s.exception.UserNotFoundException;
import uz.learn.k8s.model.DeletedUserEntity;
import uz.learn.k8s.model.UserEntity;
import uz.learn.k8s.repository.DeletedUserRepository;
import uz.learn.k8s.repository.UserRepository;
import uz.learn.k8s.service.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// deviation: §1.4 — this exercises the whole delete-and-archive flow (UserService, DeletedUserService,
// Flyway schema, JPA auditing) against real Postgres, so it is not tied to a single production class.
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UserDeletionIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DeletedUserRepository deletedUserRepository;

    @Test
    @DisplayName("Deleting a user stores a snapshot of it in deleted_users with a deletion timestamp")
    void shouldArchiveUserSnapshot_whenUserIsDeleted() {
        // given
        UserResponse created = userService.create(new UserRequest("Alice", "alice.archive@example.com"));
        UserEntity original = userRepository.findById(created.id()).orElseThrow();

        // when
        userService.delete(created.id());

        // then
        Optional<DeletedUserEntity> archived = deletedUserRepository.findById(created.id());
        assertThat(archived).hasValueSatisfying(deletedUser -> {
            assertThat(deletedUser.getName()).isEqualTo("Alice");
            assertThat(deletedUser.getEmail()).isEqualTo("alice.archive@example.com");
            assertThat(deletedUser.getCreatedAt()).isEqualTo(original.getCreatedAt());
            assertThat(deletedUser.getUpdatedAt()).isEqualTo(original.getUpdatedAt());
            assertThat(deletedUser.getDeletedAt()).isNotNull();
        });
    }

    @Test
    @DisplayName("A deleted user can no longer be found by id")
    void shouldThrowUserNotFoundException_whenFindingDeletedUser() {
        // given
        UserResponse created = userService.create(new UserRequest("Bob", "bob.archive@example.com"));
        UUID id = created.id();
        userService.delete(id);

        // when / then
        assertThatThrownBy(() -> userService.findById(id))
                .isInstanceOf(UserNotFoundException.class);
    }
}
