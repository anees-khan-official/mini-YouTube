package com.videoplatform.service;

import com.videoplatform.entity.Role;
import com.videoplatform.entity.User;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** The role is read from the database each time, so changes apply immediately. */
@Component
public class Admins {

    private final UserRepository users;

    Admins(UserRepository users) {
        this.users = users;
    }

    public boolean isAdmin(Long userId) {
        return userId != null
                && users.findById(userId).map(User::getRole).orElse(null) == Role.ADMIN;
    }

    public void require(Long userId) {
        if (!isAdmin(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only an admin can do this");
        }
    }
}
