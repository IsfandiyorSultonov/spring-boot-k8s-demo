package uz.learn.k8s.service;

import java.util.List;
import java.util.UUID;
import uz.learn.k8s.dto.request.UserRequest;
import uz.learn.k8s.dto.response.UserResponse;

public interface UserService {

    UserResponse create(UserRequest request);

    UserResponse findById(UUID id);

    List<UserResponse> findAll();

    UserResponse update(UUID id, UserRequest request);

    void delete(UUID id);
}
