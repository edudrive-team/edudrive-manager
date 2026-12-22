package com.edudrive.fleet.application.service;

import com.edudrive.booking.domain.port.VehicleUnavailabilityListener;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Transmet les incidents à M2. M2 décide de la suite des affectations. */
@Component
public class FleetBookingBridge {
    private final ObjectProvider<VehicleUnavailabilityListener> booking;
    public FleetBookingBridge(ObjectProvider<VehicleUnavailabilityListener> booking) {
        this.booking = booking;
    }
    /** Transmet l'incident à M2, qui conserve la décision de réaffectation. */
    @EventListener
    public void unavailable(FleetVehicleUnavailableEvent event) {
        var listener = booking.getIfAvailable();
        if (listener == null) throw new IllegalStateException("M2 indisponible");
        var start = event.occurredAt().atOffset(ZoneOffset.UTC);
        listener.vehicleUnavailable(event.eventId(), event.vehicleId(), start, start.plus(31, ChronoUnit.DAYS));
    }
}
