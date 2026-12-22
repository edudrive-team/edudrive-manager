package com.edudrive.booking.infrastructure.persistence.repository;

import com.edudrive.booking.infrastructure.persistence.entity.LessonTypeEntity;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface SpringDataLessonTypeRepository extends JpaRepository<LessonTypeEntity, UUID> {}
