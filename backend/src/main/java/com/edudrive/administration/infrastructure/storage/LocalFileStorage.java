package com.edudrive.administration.infrastructure.storage;

import com.edudrive.administration.domain.port.FileStorage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Stockage sur disque pour le développement et la démo. Le dossier est hors du dépôt et hors des
 * ressources web : rien n'y est servi directement.
 *
 * <p>Actif par défaut. M4 le remplace en déclarant son FileStorage et en fixant
 * edudrive.storage.provider à une autre valeur.
 */
@Component
@ConditionalOnProperty(name = "edudrive.storage.provider", havingValue = "local", matchIfMissing = true)
@EnableConfigurationProperties(LocalFileStorage.Properties.class)
public class LocalFileStorage implements FileStorage {
  /** root vide : ~/edudrive-uploads. Variable d'environnement EDUDRIVE_STORAGE_LOCAL_ROOT. */
  @ConfigurationProperties("edudrive.storage.local")
  public record Properties(String root) {}

  private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);
  private static final Pattern KEY =
      Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

  private final Path root;

  @Autowired
  public LocalFileStorage(Properties properties) throws IOException {
    this(
        properties.root() == null || properties.root().isBlank()
            ? Path.of(System.getProperty("user.home"), "edudrive-uploads")
            : Path.of(properties.root()));
  }

  /** Dossier explicite (tests). */
  public LocalFileStorage(Path root) throws IOException {
    this.root = Files.createDirectories(root).toRealPath();
    log.info("Stockage local des fichiers : {}", this.root);
  }

  @Override
  public String save(InputStream content) throws IOException {
    String key = UUID.randomUUID().toString();
    Path target = pathOf(key);
    Files.createDirectories(target.getParent());
    // Écriture dans un fichier temporaire puis renommage : jamais de fichier partiel visible.
    Path temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
    try {
      restrict(temp);
      Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
      Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
      return key;
    } finally {
      Files.deleteIfExists(temp);
    }
  }

  @Override
  public Optional<InputStream> open(String key) throws IOException {
    Path file = pathOf(key);
    return Files.isRegularFile(file) ? Optional.of(Files.newInputStream(file)) : Optional.empty();
  }

  @Override
  public void delete(String key) throws IOException {
    Files.deleteIfExists(pathOf(key));
  }

  /** La clé est validée (UUID strict) avant d'en faire un chemin : pas de « ../ » possible. */
  private Path pathOf(String key) {
    if (key == null || !KEY.matcher(key).matches())
      throw new IllegalArgumentException("Clé de stockage invalide");
    Path path = root.resolve(key.substring(0, 2)).resolve(key).normalize();
    if (!path.startsWith(root)) throw new IllegalArgumentException("Clé de stockage invalide");
    return path;
  }

  /** Lecture/écriture pour le seul compte du serveur, quand le système le permet. */
  private static void restrict(Path file) {
    try {
      Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
    } catch (UnsupportedOperationException | IOException ignored) {
      // Windows : droits hérités du dossier utilisateur.
    }
  }
}
