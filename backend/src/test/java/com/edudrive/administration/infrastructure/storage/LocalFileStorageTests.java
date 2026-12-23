package com.edudrive.administration.infrastructure.storage;

import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFileStorageTests {
  @TempDir Path root;

  private static InputStream bytes(String s) {
    return new ByteArrayInputStream(s.getBytes());
  }

  private long filesIn(Path dir) throws IOException {
    try (Stream<Path> all = Files.walk(dir)) {
      return all.filter(Files::isRegularFile).count();
    }
  }

  @Test
  void savesOpensAndDeletes() throws Exception {
    var storage = new LocalFileStorage(root);
    String key = storage.save(bytes("contenu"));
    assertThat(UUID.fromString(key)).isNotNull();
    try (var in = storage.open(key).orElseThrow()) {
      assertThat(new String(in.readAllBytes())).isEqualTo("contenu");
    }
    storage.delete(key);
    storage.delete(key); // idempotent
    assertThat(storage.open(key)).isEmpty();
    assertThat(filesIn(root)).isZero();
  }

  @Test
  void keysNeverComeFromTheUserAndCannotEscapeTheFolder() throws Exception {
    var storage = new LocalFileStorage(root);
    Files.writeString(root.getParent().resolve("secret.txt"), "hors du stockage");
    for (String bad : new String[] {"../secret.txt", "..\\secret.txt", "/etc/passwd", "", null,
        "00000000-0000-0000-0000-00000000000Z"})
      assertThatThrownBy(() -> storage.open(bad)).isInstanceOf(IllegalArgumentException.class);
    assertThat(storage.open(UUID.randomUUID().toString())).isEmpty();
  }

  @Test
  void aFailedWriteLeavesNoPartialFile() throws Exception {
    var storage = new LocalFileStorage(root);
    InputStream broken =
        new InputStream() {
          int n;

          @Override
          public int read() throws IOException {
            if (n++ < 1000) return 'x';
            throw new IOException("connexion coupée");
          }
        };
    assertThatThrownBy(() -> storage.save(broken)).isInstanceOf(IOException.class);
    assertThat(filesIn(root)).isZero();
  }
}
