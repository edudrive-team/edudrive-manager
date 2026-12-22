package com.edudrive.notifications.application.service;

import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.AccountDirectory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/** Diffuse les alertes aux responsables actifs via le répertoire public M1. */
@Service
public class StaffNotificationService {
    private final ObjectProvider<AccountDirectory> accounts;
    private final NotificationDispatcher notifications;
    public StaffNotificationService(ObjectProvider<AccountDirectory> accounts, NotificationDispatcher notifications) {
        this.accounts = accounts; this.notifications = notifications;
    }
    public void supervisors(String type, String title, String body, String source, boolean includeAdmins) {
        var directory = accounts.getIfAvailable();
        if (directory == null) throw new IllegalStateException("Répertoire M1 indisponible");
        for (var role : includeAdmins ? new UserRole[]{UserRole.SECRETARY, UserRole.ADMIN} :
                new UserRole[]{UserRole.SECRETARY}) {
            int page = 0;
            while (true) {
                var result = directory.searchStaff(role, null, page++, 100);
                for (var staff : result.items()) {
                    var account = staff.account();
                    if (account.status() == UserStatus.ACTIVE)
                        notifications.enqueue(account.id(), type, title, body, source + ":" + account.id());
                }
                if (result.items().isEmpty() || (long) page * 100 >= result.total()) break;
            }
        }
    }
}
