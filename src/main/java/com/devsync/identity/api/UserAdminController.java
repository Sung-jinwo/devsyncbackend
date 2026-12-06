package com.devsync.identity.api;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.devsync.identity.application.UserAdminService;
import com.devsync.identity.domain.Role;
import com.devsync.shared.security.CurrentUser;

@RestController
@RequestMapping("/api/v1/users")
class UserAdminController {

    private final UserAdminService users;
    private final CurrentUser currentUser;

    UserAdminController(UserAdminService users, CurrentUser currentUser) {
        this.users = users;
        this.currentUser = currentUser;
    }

    @GetMapping
    List<UserAdminService.UserSummary> list(Authentication authentication) {
        return users.list(currentUser.id(authentication));
    }

    @PatchMapping("/{userId}/role")
    UserAdminService.UserSummary changeRole(
            Authentication authentication,
            @PathVariable UUID userId,
            @Valid @RequestBody ChangeRoleRequest request) {
        return users.changeRole(currentUser.id(authentication), userId, request.role());
    }

    record ChangeRoleRequest(@NotNull Role role) {
    }
}
