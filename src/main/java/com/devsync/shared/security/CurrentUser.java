package com.devsync.shared.security;

import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Component
public class CurrentUser {

    public UUID id(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ApiException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException exception) {
            throw new ApiException(ErrorCode.INVALID_TOKEN);
        }
    }
}
