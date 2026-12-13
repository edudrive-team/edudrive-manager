package com.edudrive.pedagogy.domain.port;

import com.edudrive.pedagogy.domain.model.Assessment;
import java.util.List;

public interface PdfGeneratorPort {
    byte[] learningBook(String studentName, List<Assessment> history);
}