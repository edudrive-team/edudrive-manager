// SpringEventPublisher.java : M4 écoute avec @EventListener
package com.edudrive.pedagogy.infrastructure.adapter;

import com.edudrive.pedagogy.domain.event.AssessmentSubmittedEvent;
import com.edudrive.pedagogy.domain.port.EventPublisherPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringEventPublisher implements EventPublisherPort {
    private final ApplicationEventPublisher publisher;
    public SpringEventPublisher(ApplicationEventPublisher publisher) { this.publisher = publisher; }
    public void publish(AssessmentSubmittedEvent event) { publisher.publishEvent(event); }
}