package com.edudrive.notifications.infrastructure;

import com.edudrive.notifications.application.service.NotificationChannelProvider;
import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.users.domain.port.UserAccounts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Envoie les notifications par le serveur SMTP configuré pour l'école. */
@Component
@ConditionalOnProperty(name="edudrive.notifications.email", havingValue="smtp")
public class SmtpNotificationProvider implements NotificationChannelProvider {
    private final JavaMailSender mail;
    private final UserAccounts accounts;
    private final String from;

    public SmtpNotificationProvider(JavaMailSender mail, UserAccounts accounts,
            @Value("${edudrive.mail.from}") String from) {
        this.mail = mail;
        this.accounts = accounts;
        this.from = from;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public void deliver(NotificationEntity notification) {
        String email = accounts.findById(notification.getRecipientId())
            .map(account -> account.email())
            .filter(address -> !address.isBlank())
            .orElseThrow(() -> new IllegalStateException("Adresse email du destinataire indisponible"));
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(notification.getTitle().replaceAll("\\R", " "));
        message.setText(notification.getBody());
        // Une erreur remonte au planificateur pour que la tentative soit reprise.
        mail.send(message);
    }
}
