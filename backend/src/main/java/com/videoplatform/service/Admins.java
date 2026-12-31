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
    private final Permissions permissions;

    Admins(UserRepository users, Permissions permissions) {
        this.users = users;
        this.permissions = permissions;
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

    /** For an admin power (the panel's pages): an admin, or an account the admin gave that power. */
    public void require(Long userId, Permissions.Action power) {
        permissions.require(userId, power);
    }

    public boolean can(Long userId, Permissions.Action power) {
        return permissions.can(userId, power);
    }

    /** What this account may do in the admin panel; ROLES (the permission table itself) is for admins only. */
    public java.util.List<String> powers(Long userId) {
        java.util.List<String> list = new java.util.ArrayList<>(permissions.powers(userId).stream().map(Enum::name).toList());
        if (isAdmin(userId)) {
            list.add("ROLES");
        }
        return list;
    }
}
