package com.edudrive.notifications;

import com.edudrive.notifications.infrastructure.SmtpNotificationProvider;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.users.domain.port.UserAccounts;
import com.edudrive.users.domain.model.UserAccount;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmtpNotificationProviderTest {
    @Test void sendsToAccountEmail() {
        var mail = mock(JavaMailSender.class);
        var accounts = mock(UserAccounts.class);
        var account = mock(UserAccount.class);
        when(account.email()).thenReturn("student@example.org");
        var notification = new NotificationEntity(UUID.randomUUID(), "MESSAGE", "Message", "Bonjour", "test");
        when(accounts.findById(notification.getRecipientId())).thenReturn(Optional.of(account));
        new SmtpNotificationProvider(mail, accounts, "school@example.org").deliver(notification);
        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(message.capture());
        assertArrayEquals(new String[]{"student@example.org"}, message.getValue().getTo());
        assertEquals("Bonjour", message.getValue().getText());
    }

    @Test void unavailableRecipientLeavesDeliveryForRetry() {
        var mail = mock(JavaMailSender.class);
        var accounts = mock(UserAccounts.class);
        var provider = new SmtpNotificationProvider(mail, accounts, "school@example.org");
        var notification = new NotificationEntity(UUID.randomUUID(), "MESSAGE", "Message", "Bonjour", "test");
        when(accounts.findById(notification.getRecipientId())).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class, () -> provider.deliver(notification));
        verifyNoInteractions(mail);
    }
}
