package uz.learn.k8s.mapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import uz.learn.k8s.dto.request.UserRequest;
import uz.learn.k8s.dto.response.UserResponse;
import uz.learn.k8s.model.UserEntity;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2024-01-15T10:00:00Z");
    private static final UUID ALICE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID BOB_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final UserMapper userMapper = new UserMapperImpl();

    @Test
    @DisplayName("toResponse maps every field from the entity onto the response record")
    void shouldMapUserToUserResponse_whenUserIsProvided() {
        // given
        UserEntity user = buildUser(ALICE_ID, "Alice", "alice@example.com");

        // when
        UserResponse result = userMapper.toResponse(user);

        // then
        assertThat(result).isEqualTo(new UserResponse(ALICE_ID, "Alice", "alice@example.com", FIXED_INSTANT));
    }

    @Test
    @DisplayName("toResponseList maps every entity in the list to its response record, preserving order")
    void shouldMapUserListToUserResponseList_whenUsersAreProvided() {
        // given
        UserEntity firstUser = buildUser(ALICE_ID, "Alice", "alice@example.com");
        UserEntity secondUser = buildUser(BOB_ID, "Bob", "bob@example.com");

        // when
        List<UserResponse> result = userMapper.toResponseList(List.of(firstUser, secondUser));

        // then
        assertThat(result).containsExactly(
                new UserResponse(ALICE_ID, "Alice", "alice@example.com", FIXED_INSTANT),
                new UserResponse(BOB_ID, "Bob", "bob@example.com", FIXED_INSTANT)
        );
    }

    @Test
    @DisplayName("toResponseList returns an empty list when given an empty list")
    void shouldReturnEmptyList_whenMappingEmptyUserList() {
        // when
        List<UserResponse> result = userMapper.toResponseList(List.of());

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("toEntity maps name and email from the request and leaves id and audit fields unset")
    void shouldMapUserRequestToUser_whenRequestIsProvided() {
        // given
        UserRequest request = new UserRequest("Alice", "alice@example.com");

        // when
        UserEntity result = userMapper.toEntity(request);

        // then
        assertThat(result.getName()).isEqualTo("Alice");
        assertThat(result.getEmail()).isEqualTo("alice@example.com");
        assertThat(result.getId()).isNull();
        assertThat(result.getCreatedAt()).isNull();
        assertThat(result.getUpdatedAt()).isNull();
    }

    @Test
    @DisplayName("updateEntityFromRequest overwrites name and email but leaves id and audit fields untouched")
    void shouldUpdateExistingUser_whenUpdateEntityFromRequestIsCalled() {
        // given
        UserEntity existingUser = buildUser(ALICE_ID, "Alice", "alice@example.com");
        UserRequest request = new UserRequest("Alice Updated", "alice.updated@example.com");

        // when
        userMapper.updateEntityFromRequest(request, existingUser);

        // then
        assertThat(existingUser.getName()).isEqualTo("Alice Updated");
        assertThat(existingUser.getEmail()).isEqualTo("alice.updated@example.com");
        assertThat(existingUser.getId()).isEqualTo(ALICE_ID);
        assertThat(existingUser.getCreatedAt()).isEqualTo(FIXED_INSTANT);
    }

    private UserEntity buildUser(UUID id, String name, String email) {
        return UserEntity.builder()
                .id(id)
                .name(name)
                .email(email)
                .createdAt(FIXED_INSTANT)
                .updatedAt(FIXED_INSTANT)
                .build();
    }
}
