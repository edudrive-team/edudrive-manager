package com.edudrive.common.web;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.model.UserRole;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Vérifie l'identité et les rôles des opérations M4. */
public final class M4Access {
    private M4Access() {}

    public static AuthenticatedUser require(AuthenticatedUser user) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }

    public static boolean staff(AuthenticatedUser user) {
        return user != null && (user.role() == UserRole.ADMIN || user.role() == UserRole.SECRETARY);
    }

    public static void requireStaff(AuthenticatedUser user) {
        if (!staff(require(user))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
}
