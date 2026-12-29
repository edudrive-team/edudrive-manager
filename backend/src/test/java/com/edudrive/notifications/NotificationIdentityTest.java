package com.edudrive.notifications;

import com.edudrive.notifications.application.service.NotificationCenterService;
import com.edudrive.notifications.web.controller.NotificationController;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.model.UserRole;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationIdentityTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void ignoresForgedUserIdAndUsesJwtPrincipal() throws Exception {
        var me = new AuthenticatedUser(UUID.randomUUID(), UserRole.STUDENT);
        var other = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(me, null, List.of()));
        var center = mock(NotificationCenterService.class);
        when(center.list(me.id())).thenReturn(List.of());
        var mvc = MockMvcBuilders.standaloneSetup(new NotificationController(center))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
        mvc.perform(get("/api/notifications").param("userId", other.toString())).andExpect(status().isOk());
        verify(center).list(me.id());
        verify(center, never()).list(other);
    }
}
