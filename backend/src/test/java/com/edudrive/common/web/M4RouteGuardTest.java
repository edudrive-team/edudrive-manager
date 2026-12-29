package com.edudrive.common.web;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.model.UserRole;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class M4RouteGuardTest {
    private final M4RouteGuard.Guard guard = new M4RouteGuard.Guard();
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private void login(UserRole role) {
        var user = new AuthenticatedUser(UUID.randomUUID(), role);
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
    }
    private boolean call(String method, String path) {
        var request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return guard.preHandle(request, new MockHttpServletResponse(), new Object());
    }
    private void denied(int status, String method, String path) {
        var error = assertThrows(ResponseStatusException.class, () -> call(method, path));
        assertEquals(status, error.getStatusCode().value());
    }
    @Test void anonymousCannotAccessM4() {
        for (String path : List.of("/api/fleet/vehicles", "/api/fleet/catalog",
                "/api/notifications", "/api/communication/alerts", "/api/dashboard/fleet"))
            denied(401, "GET", path);
    }
    @Test void studentOnlyGetsReducedFleetCatalog() {
        login(UserRole.STUDENT);
        assertTrue(call("GET", "/api/fleet/catalog"));
        assertTrue(call("GET", "/api/notifications"));
        denied(403, "GET", "/api/fleet/vehicles");
        denied(403, "POST", "/api/fleet/vehicles/x/incidents");
        denied(403, "GET", "/api/dashboard/fleet");
    }
    @Test void instructorCanReadVehiclesAndHandleReadingsAndIncidents() {
        login(UserRole.INSTRUCTOR);
        assertTrue(call("GET", "/api/fleet/vehicles"));
        assertTrue(call("POST", "/api/fleet/vehicles/x/readings"));
        assertTrue(call("POST", "/api/fleet/vehicles/x/incidents/y/resolve"));
        denied(403, "POST", "/api/fleet/vehicles");
        denied(403, "GET", "/api/fleet/vehicles/x/insurance");
        denied(403, "GET", "/api/dashboard/activity");
    }
    @Test void staffCanManageFleetAndDashboard() {
        for (var role : List.of(UserRole.ADMIN, UserRole.SECRETARY)) {
            login(role);
            assertTrue(call("POST", "/api/fleet/vehicles"));
            assertTrue(call("GET", "/api/fleet/vehicles/x/repairs"));
            assertTrue(call("GET", "/api/dashboard/fleet"));
        }
    }
}
