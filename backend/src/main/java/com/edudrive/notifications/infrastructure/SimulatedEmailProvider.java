package com.edudrive.notifications.infrastructure;

import com.edudrive.notifications.application.service.NotificationChannelProvider;
import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;import org.springframework.stereotype.Component;

/**
 * Infrastructure adapter that supplies a replaceable external capability for the notifications module.
 */
@Component
public class SimulatedEmailProvider implements NotificationChannelProvider {
    private static final Logger log=LoggerFactory.getLogger(SimulatedEmailProvider.class);
    public NotificationChannel channel(){return NotificationChannel.EMAIL;}
    public void deliver(NotificationEntity notification){log.info("Simulated email accepted id={} recipient={}",notification.getId(),notification.getRecipientId());}
}
