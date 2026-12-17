package com.edudrive.administration.application.service;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.administration.domain.model.FileRejectedException;
import com.edudrive.administration.domain.model.FileType;
import com.edudrive.administration.infrastructure.storage.LocalFileStorage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class FileIntakeTests {
  static final Set<FileType> ALL = Set.of(FileType.PDF, FileType.JPEG, FileType.PNG);
  static final byte[] PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes();
  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13};
  static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F'};

  @TempDir Path root;
  LocalFileStorage storage;
  FileIntake intake;

  @BeforeEach
  void prepare() throws IOException {
    storage = new LocalFileStorage(root);
    intake = new FileIntake(storage);
  }

  private long stored() throws IOException {
    try (Stream<Path> all = Files.walk(root)) {
      return all.filter(Files::isRegularFile).count();
    }
  }

  private static String rejection(Runnable r) {
    try {
      r.run();
    } catch (FileRejectedException e) {
      return e.getCode();
    }
    throw new AssertionError("Fichier accepté à tort");
  }

  @Test
  void recognisesTheRealTypeAndComputesTheFingerprint() throws Exception {
    var file = intake.accept(new ByteArrayInputStream(PDF), "attestation.pdf", 1000, ALL);
    assertThat(file.type()).isEqualTo(FileType.PDF);
    assertThat(file.sizeBytes()).isEqualTo(PDF.length);
    assertThat(file.sha256())
        .isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(PDF)));
    try (var in = storage.open(file.storageKey()).orElseThrow()) {
      assertThat(in.readAllBytes()).isEqualTo(PDF); // les octets lus pour le type ne sont pas perdus
    }
    assertThat(intake.accept(new ByteArrayInputStream(PNG), "a.png", 1000, ALL).type())
        .isEqualTo(FileType.PNG);
    assertThat(intake.accept(new ByteArrayInputStream(JPEG), "a.jpg", 1000, ALL).type())
        .isEqualTo(FileType.JPEG);
  }

  @Test
  void theExtensionDoesNotDecideTheType() throws Exception {
    byte[] exe = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0, 4};
    assertThat(rejection(() -> intake.accept(new ByteArrayInputStream(exe), "cv.pdf", 1000, ALL)))
        .isEqualTo("FILE_TYPE_NOT_ALLOWED");
    byte[] html = "<html><script>alert(1)</script>".getBytes();
    assertThat(rejection(() -> intake.accept(new ByteArrayInputStream(html), "photo.png", 1000, ALL)))
        .isEqualTo("FILE_TYPE_NOT_ALLOWED");
    // Un PDF n'est pas une photo : la liste autorisée dépend de l'usage.
    assertThat(rejection(() -> intake.accept(
            new ByteArrayInputStream(PDF), "photo.pdf", 1000, Set.of(FileType.JPEG, FileType.PNG))))
        .isEqualTo("FILE_TYPE_NOT_ALLOWED");
    assertThat(stored()).isZero();
  }

  @Test
  void emptyAndTooLargeFilesAreRefusedAndNotKept() throws Exception {
    assertThat(rejection(() -> intake.accept(new ByteArrayInputStream(new byte[0]), "x.pdf", 1000, ALL)))
        .isEqualTo("EMPTY_FILE");
    byte[] big = Arrays.copyOf(PDF, 1001);
    assertThat(rejection(() -> intake.accept(new ByteArrayInputStream(big), "x.pdf", 1000, ALL)))
        .isEqualTo("FILE_TOO_LARGE");
    byte[] exact = Arrays.copyOf(PDF, 1000);
    assertThat(intake.accept(new ByteArrayInputStream(exact), "x.pdf", 1000, ALL).sizeBytes())
        .isEqualTo(1000);
    assertThat(stored()).isEqualTo(1);
  }

  @Test
  void theFileIsDeletedIfTheTransactionFails() throws Exception {
    TransactionSynchronizationManager.initSynchronization();
    try {
      intake.accept(new ByteArrayInputStream(PDF), "a.pdf", 1000, ALL);
      assertThat(stored()).isEqualTo(1);
      for (var s : TransactionSynchronizationManager.getSynchronizations())
        s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
      assertThat(stored()).isZero();
    } finally {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void displayNameIsCleanedAndNeverAPath() {
    assertThat(FileIntake.safeName("../../etc/passwd", FileType.PDF)).isEqualTo("passwd");
    assertThat(FileIntake.safeName("C:\\Users\\a\\cin recto.jpg", FileType.JPEG)).isEqualTo("cin recto.jpg");
    assertThat(FileIntake.safeName("a\"b<c>\r\n.pdf", FileType.PDF)).isEqualTo("abc.pdf");
    assertThat(FileIntake.safeName("..", FileType.PNG)).isEqualTo("fichier.png");
    assertThat(FileIntake.safeName(null, FileType.PDF)).isEqualTo("fichier.pdf");
  }
}
