package com.edudrive.notifications;

import com.edudrive.notifications.infrastructure.SmtpNotificationProvider;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.UserAccounts;
import java.io.*;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Vérifie la livraison SMTP sur une connexion locale sans envoyer de courrier externe. */
class SmtpNotificationDeliveryTest {
    @Test void deliversThroughLocalSmtp() throws Exception {
        var executor = Executors.newSingleThreadExecutor();
        try (var server = new ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            server.setSoTimeout(10000);
            var received = executor.submit(() -> {
                try (var socket = server.accept()) {
                    socket.setSoTimeout(10000);
                    var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                    var out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII), true);
                    var transcript = new StringBuilder();
                    boolean data = false;
                    out.print("220 localhost SMTP\r\n"); out.flush();
                    String line;
                    while ((line = in.readLine()) != null) {
                        transcript.append(line).append('\n');
                        if (data) {
                            if (line.equals(".")) { data = false; out.print("250 OK\r\n"); out.flush(); }
                        } else if (line.equalsIgnoreCase("DATA")) {
                            data = true; out.print("354 Continue\r\n"); out.flush();
                        } else if (line.equalsIgnoreCase("QUIT")) {
                            out.print("221 Bye\r\n"); out.flush(); break;
                        } else { out.print("250 OK\r\n"); out.flush(); }
                    }
                    return transcript.toString();
                }
            });
            var mail = new JavaMailSenderImpl();
            mail.setHost(server.getInetAddress().getHostAddress());
            mail.setPort(server.getLocalPort());
            var accounts = mock(UserAccounts.class);
            var account = mock(UserAccount.class);
            when(account.email()).thenReturn("student@example.org");
            var notification = new NotificationEntity(UUID.randomUUID(), "MESSAGE", "Message", "Bonjour", "local-test");
            when(accounts.findById(notification.getRecipientId())).thenReturn(Optional.of(account));
            new SmtpNotificationProvider(mail, accounts, "school@example.org").deliver(notification);
            var transcript = received.get(10, TimeUnit.SECONDS);
            assertTrue(transcript.contains("RCPT TO:<student@example.org>"));
            assertTrue(transcript.contains("Bonjour"));
        } finally { executor.shutdownNow(); }
    }
}
