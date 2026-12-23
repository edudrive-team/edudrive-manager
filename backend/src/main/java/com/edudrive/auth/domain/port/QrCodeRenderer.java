package com.edudrive.auth.domain.port;

/** Dessine un QR code (image PNG) ; implémenté avec zxing dans l'infrastructure. */
public interface QrCodeRenderer {
  byte[] png(String text);
}
