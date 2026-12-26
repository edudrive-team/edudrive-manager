// pedagogy/web/PedagogyAccess.java
package com.edudrive.pedagogy.web;

import com.edudrive.pedagogy.domain.port.LessonReadPort;
import com.edudrive.security.*;
import com.edudrive.users.domain.model.UserRole;
import java.security.Principal;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class PedagogyAccess {
    private final LessonReadPort lessons;
    public PedagogyAccess(LessonReadPort lessons) { this.lessons = lessons; }

    public AuthenticatedUser require(Principal principal, UserRole... roles) {
        if (!(principal instanceof AuthenticatedUser user))
            throw new ApiException(ApiException.Kind.UNAUTHENTICATED,
                    "AUTHENTICATION_REQUIRED", "Authentification obligatoire.");
        if (roles.length > 0 && !Arrays.asList(roles).contains(user.role())) throw forbidden();
        return user;
    }

    public AuthenticatedUser readStudent(Principal principal, UUID studentId) {
        AuthenticatedUser u = require(principal);
        boolean ok = switch (u.role()) {
            case ADMIN, SECRETARY -> true;
            case STUDENT -> u.id().equals(studentId);
            case INSTRUCTOR -> lessons.instructorFollows(u.id(), studentId);
        };
        if (!ok) throw forbidden();
        return u;
    }

    private static ApiException forbidden() {
        return new ApiException(ApiException.Kind.FORBIDDEN, "FORBIDDEN", "Droits insuffisants.");
    }
}