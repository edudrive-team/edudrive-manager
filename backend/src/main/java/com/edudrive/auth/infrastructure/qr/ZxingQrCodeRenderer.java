package com.edudrive.auth.infrastructure.qr;

import com.edudrive.auth.domain.port.QrCodeRenderer;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Component;

/** QR code PNG noir et blanc, sans dépendre du module « javase » de zxing. */
@Component
public class ZxingQrCodeRenderer implements QrCodeRenderer {
  private static final int SIZE = 280;

  @Override
  public byte[] png(String text) {
    try {
      BitMatrix matrix =
          new QRCodeWriter()
              .encode(text, BarcodeFormat.QR_CODE, SIZE, SIZE,
                  Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
      var image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_BYTE_BINARY);
      for (int x = 0; x < matrix.getWidth(); x++)
        for (int y = 0; y < matrix.getHeight(); y++)
          image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
      var out = new ByteArrayOutputStream();
      ImageIO.write(image, "png", out);
      return out.toByteArray();
    } catch (WriterException | IOException e) {
      throw new IllegalStateException("QR code impossible à générer", e);
    }
  }
}
