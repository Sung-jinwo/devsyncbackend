package com.devsync.identity.application;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserEntity;
import com.devsync.identity.persistence.UserRepository;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Service
public class UserAdminService {

    private final UserRepository users;
    private final IdentityDirectory directory;

    UserAdminService(UserRepository users, IdentityDirectory directory) {
        this.users = users;
        this.directory = directory;
    }

    @Transactional(readOnly = true)
    public List<UserSummary> list(UUID actorId) {
        requireAdmin(actorId);
        return users.findAll().stream()
                .map(UserSummary::from)
                .sorted(Comparator.comparing(UserSummary::email))
                .toList();
    }

    @Transactional
    public UserSummary changeRole(UUID actorId, UUID userId, Role role) {
        requireAdmin(actorId);
        UserEntity user = directory.require(userId);
        user.changeRole(role);
        return UserSummary.from(user);
    }

    private void requireAdmin(UUID actorId) {
        if (directory.roleOf(actorId) != Role.ADMIN) {
            throw new ApiException(ErrorCode.ADMIN_REQUIRED);
        }
    }

    public record UserSummary(UUID id, String email, String displayName, Role role, boolean active) {
        static UserSummary from(UserEntity user) {
            return new UserSummary(user.id(), user.email(), user.displayName(), user.role(), user.active());
        }
    }
}
