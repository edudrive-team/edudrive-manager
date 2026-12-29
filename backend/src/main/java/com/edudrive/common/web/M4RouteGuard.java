package com.edudrive.common.web;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.model.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Protection des routes M4, en complément des règles de SecurityConfig. */
@Configuration
public class M4RouteGuard implements WebMvcConfigurer {
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new Guard()).addPathPatterns(
            "/api/fleet/**", "/api/dashboard/**", "/api/notifications/**", "/api/communication/**");
    }

    static final class Guard implements HandlerInterceptor {
        private final AntPathMatcher paths = new AntPathMatcher();
        @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            var user = M4Access.require(auth != null && auth.getPrincipal() instanceof AuthenticatedUser u ? u : null);
            String path = request.getServletPath();
            if (path.isEmpty()) path = request.getRequestURI().substring(request.getContextPath().length());
            boolean get = "GET".equals(request.getMethod());
            if (path.startsWith("/api/dashboard/") || path.equals("/api/dashboard")) M4Access.requireStaff(user);
            if (path.startsWith("/api/fleet/") || path.equals("/api/fleet")) {
                // Le catalogue ne contient que les informations utiles à la réservation.
                if (get && path.equals("/api/fleet/catalog")) return true;
                boolean instructorRoute = (get && (paths.match("/api/fleet/vehicles", path)
                    || paths.match("/api/fleet/vehicles/{id}", path)
                    || paths.match("/api/fleet/vehicles/{id}/eligibility", path)))
                    || ((get || "POST".equals(request.getMethod())) &&
                        (paths.match("/api/fleet/vehicles/{id}/readings", path)
                        || paths.match("/api/fleet/vehicles/{id}/incidents", path)))
                    || ("POST".equals(request.getMethod()) &&
                        paths.match("/api/fleet/vehicles/{id}/incidents/{incidentId}/claim", path))
                    || ("POST".equals(request.getMethod()) &&
                        paths.match("/api/fleet/vehicles/{id}/incidents/{incidentId}/resolve", path));
                if (!M4Access.staff(user) && !(instructorRoute && user.role() == UserRole.INSTRUCTOR))
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            return true;
        }
    }
}
