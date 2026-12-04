package io.github.xoage.library.web;

import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.model.Role;

public record UserResponse(Integer id, String username, Role role) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.id(), user.username(), user.role());
    }
}
