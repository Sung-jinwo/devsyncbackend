package com.devsync.identity.application;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserDirectory;
import com.devsync.identity.domain.UserEntity;
import com.devsync.identity.persistence.UserRepository;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Service
public class IdentityDirectory implements UserDirectory {

    private final UserRepository users;

    public IdentityDirectory(UserRepository users) {
        this.users = users;
    }

    @Override
    public boolean exists(UUID userId) {
        return users.existsById(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Role roleOf(UUID userId) {
        return require(userId).role();
    }

    public UserEntity require(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }
}
