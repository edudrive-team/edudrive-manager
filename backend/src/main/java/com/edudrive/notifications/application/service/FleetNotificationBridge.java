package com.edudrive.notifications.application.service;

import com.edudrive.fleet.application.service.FleetVehicleUnavailableEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Transforme les incidents de flotte publiés en notifications pour les personnes concernées. */
@Component
public class FleetNotificationBridge {
    private final NotificationDispatcher dispatcher;
    private final StaffNotificationService staff;
    public FleetNotificationBridge(NotificationDispatcher dispatcher, StaffNotificationService staff){
        this.dispatcher=dispatcher; this.staff=staff;
    }
    @EventListener
    public void reportIncidentToReporter(FleetVehicleUnavailableEvent event){
        staff.supervisors("FLEET_INCIDENT", "Incident véhicule",
                "Le véhicule " + event.registration() + " est indisponible.",
                "fleet-incident-staff:" + event.incidentId(), true);
        if(event.reportedBy()==null)return;
        dispatcher.enqueue(event.reportedBy(),"FLEET_INCIDENT","Véhicule indisponible",
                "Le véhicule "+event.registration()+" a été signalé hors service.","fleet-incident-reporter:"+event.incidentId());
    }
}
