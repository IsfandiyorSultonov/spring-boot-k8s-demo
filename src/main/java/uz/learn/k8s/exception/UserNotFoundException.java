package uz.learn.k8s.exception;

import java.util.UUID;

public class UserNotFoundException extends BusinessException {

    public UserNotFoundException(UUID id) {
        super("User with ID %s was not found".formatted(id));
    }
}
