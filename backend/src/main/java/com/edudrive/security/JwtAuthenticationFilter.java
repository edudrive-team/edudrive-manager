package com.edudrive.security;

import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.RolePermissions;
import com.edudrive.users.domain.port.UserAccounts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lit « Authorization: Bearer ... ». Un jeton absent ou invalide laisse la requête anonyme : ce sont
 * les règles d'accès, ou les modules de M2, qui répondent 401.
 *
 * <p>Le compte est relu en base : un compte désactivé perd l'accès tout de suite, et le rôle appliqué
 * est celui de la base, pas celui écrit dans le jeton. Il en va de même des droits du rôle.
 *
 * <p>Volontairement sans @Component : Spring Boot l'enregistrerait aussi hors de la chaîne de
 * sécurité.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {
  private static final String PREFIX = "Bearer ";

  private final JwtService jwt;
  private final UserAccounts users;
  private final RolePermissions permissions;

  public JwtAuthenticationFilter(
      JwtService jwt, UserAccounts users, RolePermissions permissions) {
    this.jwt = jwt;
    this.users = users;
    this.permissions = permissions;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Optional<AuthenticatedUser> user =
        bearerToken(request)
            .flatMap(jwt::authenticate)
            .flatMap(claimed -> users.findById(claimed.id()))
            .filter(account -> account.status() == UserStatus.ACTIVE)
            .map(account -> new AuthenticatedUser(account.id(), account.role()));
    if (user.isEmpty()) {
      chain.doFilter(request, response);
      return;
    }
    var role = user.get().role();
    var authorities = new ArrayList<SimpleGrantedAuthority>();
    authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
    permissions.of(role).forEach(p -> authorities.add(new SimpleGrantedAuthority(p.name())));
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(user.get(), null, authorities));
    SecurityContextHolder.setContext(context);
    chain.doFilter(new AuthenticatedRequest(request, user.get()), response);
  }

  private static Optional<String> bearerToken(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header == null || !header.regionMatches(true, 0, PREFIX, 0, PREFIX.length()))
      return Optional.empty();
    return Optional.of(header.substring(PREFIX.length()).trim());
  }

  /** Expose l'utilisateur comme Principal servlet, lu par les contrôleurs de tous les modules. */
  private static final class AuthenticatedRequest extends HttpServletRequestWrapper {
    private final AuthenticatedUser user;

    AuthenticatedRequest(HttpServletRequest request, AuthenticatedUser user) {
      super(request);
      this.user = user;
    }

    @Override
    public Principal getUserPrincipal() {
      return user;
    }

    @Override
    public String getRemoteUser() {
      return user.getName();
    }

    @Override
    public boolean isUserInRole(String role) {
      return user.role().name().equals(role);
    }
  }
}
