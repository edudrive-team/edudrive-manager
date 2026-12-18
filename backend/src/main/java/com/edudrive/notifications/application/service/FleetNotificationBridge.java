package com.edudrive.notifications.application.service;

import com.edudrive.fleet.application.service.FleetVehicleUnavailableEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Component of the notifications module. This type keeps its responsibility within the package layer indicated by its location.
 */
@Component
public class FleetNotificationBridge {
    private final NotificationDispatcher dispatcher;
    public FleetNotificationBridge(NotificationDispatcher dispatcher){this.dispatcher=dispatcher;}
    @EventListener
    public void reportIncidentToReporter(FleetVehicleUnavailableEvent event){
        if(event.reportedBy()==null)return;
        dispatcher.enqueue(event.reportedBy(),"FLEET_INCIDENT","Véhicule indisponible",
                "Le véhicule "+event.registration()+" a été signalé hors service.","fleet-incident-reporter:"+event.incidentId());
    }
}
