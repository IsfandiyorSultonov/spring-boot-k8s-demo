package uz.learn.k8s.service.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uz.learn.k8s.dto.request.UserRequest;
import uz.learn.k8s.dto.response.UserResponse;
import uz.learn.k8s.exception.EmailAlreadyExistsException;
import uz.learn.k8s.exception.UserNotFoundException;
import uz.learn.k8s.mapper.UserMapper;
import uz.learn.k8s.model.UserEntity;
import uz.learn.k8s.repository.UserRepository;
import uz.learn.k8s.service.DeletedUserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final UUID ALICE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID BOB_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID UNKNOWN_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private DeletedUserService deletedUserService;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    @DisplayName("create returns the saved user when the email is not already registered")
    void shouldCreateUser_whenEmailIsNotTaken() {
        // given
        UserRequest request = buildUserRequest("Alice", "alice@example.com");
        UserEntity userToSave = buildUser(null, "Alice", "alice@example.com");
        UserEntity savedUser = buildUser(ALICE_ID, "Alice", "alice@example.com");
        UserResponse expectedResponse = buildUserResponse(ALICE_ID, "Alice", "alice@example.com");
        given(userRepository.existsByEmail(request.email())).willReturn(false);
        given(userMapper.toEntity(request)).willReturn(userToSave);
        given(userRepository.save(userToSave)).willReturn(savedUser);
        given(userMapper.toResponse(savedUser)).willReturn(expectedResponse);

        // when
        UserResponse result = userService.create(request);

        // then
        assertThat(result).isEqualTo(expectedResponse);
    }

    @Test
    @DisplayName("create throws EmailAlreadyExistsException and never persists when the email is already registered")
    void shouldThrowEmailAlreadyExistsException_whenEmailIsAlreadyTaken() {
        // given
        UserRequest request = buildUserRequest("Alice", "alice@example.com");
        given(userRepository.existsByEmail(request.email())).willReturn(true);

        // when / then
        assertThatThrownBy(() -> userService.create(request))
                .isInstanceOf(EmailAlreadyExistsException.class)
                .hasMessageContaining(request.email());
        then(userRepository).should(never()).save(any());
    }

    @Test
    @DisplayName("findById returns the matching user when it exists")
    void shouldReturnUser_whenUserExists() {
        // given
        UserEntity user = buildUser(ALICE_ID, "Alice", "alice@example.com");
        UserResponse expectedResponse = buildUserResponse(ALICE_ID, "Alice", "alice@example.com");
        given(userRepository.findById(ALICE_ID)).willReturn(Optional.of(user));
        given(userMapper.toResponse(user)).willReturn(expectedResponse);

        // when
        UserResponse result = userService.findById(ALICE_ID);

        // then
        assertThat(result).isEqualTo(expectedResponse);
    }

    @Test
    @DisplayName("findById throws UserNotFoundException when no user matches the id")
    void shouldThrowUserNotFoundException_whenUserDoesNotExistOnFindById() {
        // given
        given(userRepository.findById(UNKNOWN_ID)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> userService.findById(UNKNOWN_ID))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(UNKNOWN_ID.toString());
    }

    @Test
    @DisplayName("findAll returns every mapped user when users exist")
    void shouldReturnAllUsers_whenUsersExist() {
        // given
        UserEntity firstUser = buildUser(ALICE_ID, "Alice", "alice@example.com");
        UserEntity secondUser = buildUser(BOB_ID, "Bob", "bob@example.com");
        UserResponse firstResponse = buildUserResponse(ALICE_ID, "Alice", "alice@example.com");
        UserResponse secondResponse = buildUserResponse(BOB_ID, "Bob", "bob@example.com");
        given(userRepository.findAll()).willReturn(List.of(firstUser, secondUser));
        given(userMapper.toResponseList(List.of(firstUser, secondUser)))
                .willReturn(List.of(firstResponse, secondResponse));

        // when
        List<UserResponse> result = userService.findAll();

        // then
        assertThat(result).containsExactly(firstResponse, secondResponse);
    }

    @Test
    @DisplayName("findAll returns an empty list when no users exist")
    void shouldReturnEmptyList_whenNoUsersExist() {
        // given
        given(userRepository.findAll()).willReturn(List.of());
        given(userMapper.toResponseList(List.of())).willReturn(List.of());

        // when
        List<UserResponse> result = userService.findAll();

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("update applies the request onto the existing user when the email is not taken by another user")
    void shouldUpdateUser_whenEmailIsNotTakenByAnotherUser() {
        // given
        UserRequest request = buildUserRequest("Alice Updated", "alice.updated@example.com");
        UserEntity existingUser = buildUser(ALICE_ID, "Alice", "alice@example.com");
        UserResponse expectedResponse = buildUserResponse(ALICE_ID, "Alice Updated", "alice.updated@example.com");
        given(userRepository.findById(ALICE_ID)).willReturn(Optional.of(existingUser));
        given(userRepository.existsByEmailAndIdNot(request.email(), ALICE_ID)).willReturn(false);
        given(userMapper.toResponse(existingUser)).willReturn(expectedResponse);

        // when
        UserResponse result = userService.update(ALICE_ID, request);

        // then
        assertThat(result).isEqualTo(expectedResponse);
        then(userMapper).should().updateEntityFromRequest(request, existingUser);
    }

    @Test
    @DisplayName("update throws EmailAlreadyExistsException when the new email belongs to another user")
    void shouldThrowEmailAlreadyExistsException_whenUpdatingToEmailTakenByAnotherUser() {
        // given
        UserRequest request = buildUserRequest("Alice", "bob@example.com");
        UserEntity existingUser = buildUser(ALICE_ID, "Alice", "alice@example.com");
        given(userRepository.findById(ALICE_ID)).willReturn(Optional.of(existingUser));
        given(userRepository.existsByEmailAndIdNot(request.email(), ALICE_ID)).willReturn(true);

        // when / then
        assertThatThrownBy(() -> userService.update(ALICE_ID, request))
                .isInstanceOf(EmailAlreadyExistsException.class)
                .hasMessageContaining(request.email());
        then(userMapper).should(never()).updateEntityFromRequest(any(), any());
    }

    @Test
    @DisplayName("update throws UserNotFoundException when no user matches the id")
    void shouldThrowUserNotFoundException_whenUpdatingNonExistentUser() {
        // given
        UserRequest request = buildUserRequest("Alice", "alice@example.com");
        given(userRepository.findById(UNKNOWN_ID)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> userService.update(UNKNOWN_ID, request))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(UNKNOWN_ID.toString());
    }

    @Test
    @DisplayName("delete removes the user when it exists")
    void shouldDeleteUser_whenUserExists() {
        // given
        UserEntity user = buildUser(ALICE_ID, "Alice", "alice@example.com");
        given(userRepository.findById(ALICE_ID)).willReturn(Optional.of(user));

        // when
        userService.delete(ALICE_ID);

        // then
        then(userRepository).should().delete(user);
    }

    @Test
    @DisplayName("delete throws UserNotFoundException and neither archives nor deletes when no user matches the id")
    void shouldThrowUserNotFoundException_whenDeletingNonExistentUser() {
        // given
        given(userRepository.findById(UNKNOWN_ID)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> userService.delete(UNKNOWN_ID))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(UNKNOWN_ID.toString());
        then(userRepository).should(never()).delete(any());
        then(deletedUserService).should(never()).archive(any());
    }

    private UserEntity buildUser(UUID id, String name, String email) {
        return UserEntity.builder()
                .id(id)
                .name(name)
                .email(email)
                .build();
    }

    private UserRequest buildUserRequest(String name, String email) {
        return new UserRequest(name, email);
    }

    private UserResponse buildUserResponse(UUID id, String name, String email) {
        return new UserResponse(id, name, email, null);
    }
}
