// exams/domain/port/Readiness.java : lu aussi par M2
package com.edudrive.exams.domain.port;

import java.time.LocalDate;
import java.util.*;

public interface Readiness {
    record Result(int score, boolean eligible, LocalDate advisedDate, List<String> toStrengthen) { }
    Result of(UUID studentId);
}