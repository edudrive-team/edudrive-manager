package com.edudrive.pedagogy.domain.port;

import com.edudrive.pedagogy.domain.event.AssessmentSubmittedEvent;

public interface EventPublisherPort {
    void publish(AssessmentSubmittedEvent event);
}