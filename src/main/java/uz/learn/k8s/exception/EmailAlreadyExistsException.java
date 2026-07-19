package uz.learn.k8s.exception;

public class EmailAlreadyExistsException extends BusinessException {

    public EmailAlreadyExistsException(String email) {
        super("Email address %s is already registered".formatted(email));
    }
}
