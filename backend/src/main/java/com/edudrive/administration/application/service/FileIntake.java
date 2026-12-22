package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.FileRejectedException;
import com.edudrive.administration.domain.model.FileType;
import com.edudrive.administration.domain.model.StoredFile;
import com.edudrive.administration.domain.port.FileStorage;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.io.UncheckedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Porte d'entrée unique des fichiers : vérifie le type réel et la taille, calcule l'empreinte
 * SHA-256 et range le fichier. Si la transaction de l'appelant échoue ensuite, le fichier est
 * supprimé : pas de fichier orphelin sans ligne en base.
 */
@Service
public class FileIntake {
  private static final Logger log = LoggerFactory.getLogger(FileIntake.class);

  private final FileStorage storage;

  public FileIntake(FileStorage storage) {
    this.storage = storage;
  }

  public StoredFile accept(
      InputStream content, String declaredName, long maxBytes, Set<FileType> allowed) {
    try (var in = new PushbackInputStream(content, FileType.SIGNATURE_LENGTH)) {
      byte[] head = new byte[FileType.SIGNATURE_LENGTH];
      int read = in.readNBytes(head, 0, head.length);
      if (read == 0) throw new FileRejectedException("EMPTY_FILE", "Le fichier est vide.");
      var type =
          FileType.detect(head, read)
              .filter(allowed::contains)
              .orElseThrow(
                  () ->
                      new FileRejectedException(
                          "FILE_TYPE_NOT_ALLOWED", "Types acceptés : " + names(allowed) + "."));
      in.unread(head, 0, read);

      var digest = sha256();
      var limited = new LimitedInputStream(new DigestInputStream(in, digest), maxBytes);
      String key = storage.save(limited);
      if (limited.exceeded) {
        storage.delete(key);
        throw tooLarge(maxBytes);
      }
      deleteOnRollback(key);
      return new StoredFile(
          key, type, limited.count, HexFormat.of().formatHex(digest.digest()), safeName(declaredName, type));
    } catch (LimitExceeded e) {
      throw tooLarge(maxBytes);
    } catch (IOException e) {
      throw new UncheckedIOException("Stockage du fichier impossible", e);
    }
  }

  /** Supprime le fichier une fois la suppression de sa ligne validée en base (pas avant). */
  public void discardAfterCommit(String key) {
    Runnable delete =
        () -> {
          try {
            storage.delete(key);
          } catch (IOException e) {
            log.warn("Fichier non supprimé après validation : {}", key, e);
          }
        };
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      delete.run();
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            delete.run();
          }
        });
  }

  /** Nom d'affichage seulement : jamais utilisé comme chemin. */
  static String safeName(String declared, FileType type) {
    String name = declared == null ? "" : declared;
    name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
    name = name.replaceAll("[\\p{Cntrl}\"<>:|?*]", "").strip();
    if (name.isEmpty() || name.equals(".") || name.equals("..")) name = "fichier." + type.extension();
    return name.length() > 200 ? name.substring(name.length() - 200) : name;
  }

  private void deleteOnRollback(String key) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCompletion(int status) {
            if (status == STATUS_COMMITTED) return;
            try {
              storage.delete(key);
            } catch (IOException e) {
              log.warn("Fichier orphelin non supprimé après annulation : {}", key, e);
            }
          }
        });
  }

  private static FileRejectedException tooLarge(long maxBytes) {
    return new FileRejectedException(
        "FILE_TOO_LARGE", "Taille maximale : " + (maxBytes / (1024 * 1024)) + " Mo.");
  }

  private static String names(Set<FileType> allowed) {
    return String.join(", ", allowed.stream().map(Enum::name).sorted().toList());
  }

  private static MessageDigest sha256() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static final class LimitExceeded extends IOException {}

  /** Coupe la lecture au-delà de la limite : un fichier trop gros n'est jamais écrit en entier. */
  private static final class LimitedInputStream extends FilterInputStream {
    private final long max;
    long count;
    boolean exceeded;

    LimitedInputStream(InputStream in, long max) {
      super(in);
      this.max = max;
    }

    @Override
    public int read() throws IOException {
      int b = super.read();
      if (b >= 0) add(1);
      return b;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
      int n = super.read(b, off, len);
      if (n > 0) add(n);
      return n;
    }

    private void add(long n) throws IOException {
      count += n;
      if (count > max) {
        exceeded = true;
        throw new LimitExceeded();
      }
    }
  }
}
