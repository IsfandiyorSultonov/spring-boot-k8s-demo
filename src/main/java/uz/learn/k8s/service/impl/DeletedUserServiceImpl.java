package uz.learn.k8s.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.learn.k8s.mapper.DeletedUserMapper;
import uz.learn.k8s.model.DeletedUserEntity;
import uz.learn.k8s.model.UserEntity;
import uz.learn.k8s.repository.DeletedUserRepository;
import uz.learn.k8s.service.DeletedUserService;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class DeletedUserServiceImpl implements DeletedUserService {

    private final DeletedUserRepository deletedUserRepository;
    private final DeletedUserMapper deletedUserMapper;

    @Override
    @Transactional
    public void archive(UserEntity user) {
        DeletedUserEntity deletedUser = deletedUserMapper.toDeletedUser(user);
        deletedUserRepository.save(deletedUser);
        log.info("User archived: id={}", deletedUser.getId());
    }
}
