package uz.learn.k8s.service.impl;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.learn.k8s.dto.request.UserRequest;
import uz.learn.k8s.dto.response.UserResponse;
import uz.learn.k8s.exception.EmailAlreadyExistsException;
import uz.learn.k8s.exception.UserNotFoundException;
import uz.learn.k8s.mapper.UserMapper;
import uz.learn.k8s.model.UserEntity;
import uz.learn.k8s.repository.UserRepository;
import uz.learn.k8s.service.DeletedUserService;
import uz.learn.k8s.service.UserService;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final DeletedUserService deletedUserService;

    @Override
    @Transactional
    public UserResponse create(UserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }
        UserEntity user = userMapper.toEntity(request);
        UserEntity savedUser = userRepository.save(user);
        log.info("User created: id={}, email={}", savedUser.getId(), savedUser.getEmail());
        return userMapper.toResponse(savedUser);
    }

    @Override
    public UserResponse findById(UUID id) {
        UserEntity user = findUserOrThrow(id);
        return userMapper.toResponse(user);
    }

    @Override
    public List<UserResponse> findAll() {
        return userMapper.toResponseList(userRepository.findAll());
    }

    @Override
    @Transactional
    public UserResponse update(UUID id, UserRequest request) {
        UserEntity user = findUserOrThrow(id);
        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new EmailAlreadyExistsException(request.email());
        }
        userMapper.updateEntityFromRequest(request, user);
        log.info("User updated: id={}", user.getId());
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        UserEntity user = findUserOrThrow(id);
        deletedUserService.archive(user);
        userRepository.delete(user);
        log.info("User deleted: id={}", id);
    }

    private UserEntity findUserOrThrow(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }
}
