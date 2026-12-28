// StudentAccessAdapter.java : utilise les interfaces publiques de M1
package com.edudrive.pedagogy.infrastructure.adapter;

import com.edudrive.pedagogy.domain.port.StudentAccessPort;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.*;
import com.edudrive.users.domain.port.*;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component("pedagogyStudentAccessAdapter")
public class StudentAccessAdapter implements StudentAccessPort {
    private final UserAccounts users;
    private final StudentProfiles profiles;
    public StudentAccessAdapter(UserAccounts users, StudentProfiles profiles) {
        this.users = users;
        this.profiles = profiles;
    }

    public boolean isActiveStudent(UUID id) {
        boolean account = users.findById(id)
                .filter(u -> u.role() == UserRole.STUDENT && u.status() == UserStatus.ACTIVE)
                .isPresent();
        return account && profiles.find(id)
                .map(p -> p.status() == StudentStatus.ACTIVE).orElse(false);
    }

    public String fullName(UUID id) {
        return users.findById(id).map(u -> u.firstName() + " " + u.lastName())
                .orElseThrow(() -> new ApiException(
                        ApiException.Kind.NOT_FOUND, "STUDENT_NOT_FOUND", "Élève introuvable."));
    }
}