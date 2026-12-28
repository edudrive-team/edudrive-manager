// PdfGeneratorPort.java (remplacer)
package com.edudrive.pedagogy.domain.port;
import com.edudrive.pedagogy.domain.model.Assessment;
import java.util.*;
public interface PdfGeneratorPort {
    byte[] learningBook(String studentName, List<Assessment> history, Map<Long, String> labels);
    byte[] sessionReport(String studentName, Assessment a, Map<Long, String> labels, byte[] signature);
}