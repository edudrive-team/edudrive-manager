package com.edudrive.communication.application.service;

import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.common.web.M4Access;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Vérifie la participation au contexte avant de lire ou d'écrire une conversation. */
@Component
public class CommunicationAccess {
    private final LessonRepository lessons;
    private final StudentProfiles students;
    private final UserAccounts users;
    public CommunicationAccess(LessonRepository lessons, StudentProfiles students, UserAccounts users) {
        this.lessons = lessons; this.students = students; this.users = users;
    }
    private Set<UUID> participants(String type, UUID id) {
        Set<UUID> ids = new HashSet<>();
        if ("LESSON".equalsIgnoreCase(type)) {
            var l = lessons.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            ids.add(l.getStudentId());
            if (l.getInstructorId() != null) ids.add(l.getInstructorId());
        } else if ("DOSSIER".equalsIgnoreCase(type)) {
            var p = students.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            ids.add(p.userId());
            if (p.referentInstructorId() != null) ids.add(p.referentInstructorId());
        } else throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contexte invalide");
        return ids;
    }
    public void check(AuthenticatedUser me, String type, UUID id, UUID target) {
        M4Access.require(me);
        var ids = participants(type, id);
        if (!M4Access.staff(me) && !ids.contains(me.id())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (target != null && !ids.contains(target)) {
            boolean staffTarget = users.findById(target).filter(a -> a.status() == UserStatus.ACTIVE)
                .map(a -> a.role() == UserRole.ADMIN || a.role() == UserRole.SECRETARY).orElse(false);
            if (!staffTarget) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
