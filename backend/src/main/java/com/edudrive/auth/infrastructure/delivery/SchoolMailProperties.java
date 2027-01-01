package com.edudrive.auth.infrastructure.delivery;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Emails de l'école, sous edudrive.mail. Le serveur SMTP se règle sous spring.mail.
 *
 * @param from adresse d'expédition
 * @param publicUrl adresse de l'API vue depuis le téléphone de l'élève (lien d'activation)
 */
@Validated
@ConfigurationProperties("edudrive.mail")
public record SchoolMailProperties(
    @DefaultValue("no-reply@edudrive.local") @NotBlank @Email String from,
    @DefaultValue("http://localhost:8080") @NotNull URI publicUrl) {}
