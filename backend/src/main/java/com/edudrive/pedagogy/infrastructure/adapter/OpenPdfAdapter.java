// OpenPdfAdapter.java
package com.edudrive.pedagogy.infrastructure.adapter;

import com.edudrive.pedagogy.domain.model.*;
import com.edudrive.pedagogy.domain.port.PdfGeneratorPort;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfWriter;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List; // évite le conflit avec com.lowagie.text.List
import org.springframework.stereotype.Component;

@Component
public class OpenPdfAdapter implements PdfGeneratorPort {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.of("Africa/Casablanca"));

    public byte[] learningBook(String name, List<Assessment> history, Map<Long, String> labels) {
        return build("Livret d'apprentissage - " + name, history, labels, null);
    }

    public byte[] sessionReport(String name, Assessment a, Map<Long, String> labels, byte[] signature) {
        return build("Compte rendu de séance - " + name, List.of(a), labels, signature);
    }

    private byte[] build(String title, List<Assessment> list, Map<Long, String> labels, byte[] signature) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document();
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph(title, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16)));
            for (Assessment a : list) {
                doc.add(new Paragraph("\nSéance du " + DATE.format(a.createdAt())));
                for (AssessmentItem i : a.items()) {
                    doc.add(new Paragraph("- " + labels.getOrDefault(i.competencyId(), "?")
                            + " : " + i.level().getLabel()
                            + (i.comment() == null ? "" : " (" + i.comment() + ")")));
                }
                if (a.comment() != null) doc.add(new Paragraph("Observations : " + a.comment()));
            }
            if (signature != null) {
                doc.add(new Paragraph("\nSignature de l'élève :"));
                Image image = Image.getInstance(signature);
                image.scaleToFit(200, 80);
                doc.add(image);
            }
            doc.close();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Génération PDF impossible", e);
        }
        return out.toByteArray();
    }
}