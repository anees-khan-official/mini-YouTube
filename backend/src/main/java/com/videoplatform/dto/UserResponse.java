package com.videoplatform.dto;

import com.videoplatform.entity.Role;
import com.videoplatform.entity.User;

public record UserResponse(Long id, String name, String email, Role role, String about, String avatarUrl,
        boolean saveHistory, boolean guest) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getAbout(),
                u.getAvatarUrl(), u.isSaveHistory(), u.isGuest());
    }
}
