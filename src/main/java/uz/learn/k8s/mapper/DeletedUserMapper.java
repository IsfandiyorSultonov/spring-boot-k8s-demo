package uz.learn.k8s.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import uz.learn.k8s.model.DeletedUserEntity;
import uz.learn.k8s.model.UserEntity;

@Mapper(componentModel = "spring")
public interface DeletedUserMapper {

    @Mapping(target = "deletedAt", ignore = true)
    DeletedUserEntity toDeletedUser(UserEntity user);
}
