package com.edudrive.administration.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Types acceptés, reconnus par leur signature (premiers octets) et non par l'extension ou le
 * Content-Type envoyés, que le client choisit librement.
 */
public enum FileType {
  PDF("application/pdf", "pdf", new byte[] {'%', 'P', 'D', 'F', '-'}),
  JPEG("image/jpeg", "jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
  PNG("image/png", "png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});

  /** Octets à lire pour reconnaître n'importe lequel des types. */
  public static final int SIGNATURE_LENGTH = 8;

  private final String mediaType;
  private final String extension;
  private final byte[] signature;

  FileType(String mediaType, String extension, byte[] signature) {
    this.mediaType = mediaType;
    this.extension = extension;
    this.signature = signature;
  }

  public String mediaType() {
    return mediaType;
  }

  public String extension() {
    return extension;
  }

  public static Optional<FileType> detect(byte[] head, int length) {
    return Arrays.stream(values())
        .filter(
            t ->
                length >= t.signature.length
                    && Arrays.equals(head, 0, t.signature.length, t.signature, 0, t.signature.length))
        .findFirst();
  }
}
