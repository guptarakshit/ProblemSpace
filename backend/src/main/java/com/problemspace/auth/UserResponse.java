package com.problemspace.auth;

import com.problemspace.user.Role;
import com.problemspace.user.User;

public record UserResponse(Long id, String username, Role role) {

    static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole());
    }

    static UserResponse from(AuthenticatedUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole());
    }
}
