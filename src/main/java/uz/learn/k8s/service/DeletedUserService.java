package uz.learn.k8s.service;

import uz.learn.k8s.model.UserEntity;

public interface DeletedUserService {

    void archive(UserEntity user);
}
