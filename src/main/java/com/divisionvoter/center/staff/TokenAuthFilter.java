package com.divisionvoter.center.staff;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class TokenAuthFilter extends OncePerRequestFilter {
  private final StaffSessionRepository sessions;

  public TokenAuthFilter(StaffSessionRepository sessions) {
    this.sessions = sessions;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith("Bearer ")) {
      sessions.findById(header.substring(7)).ifPresent(session -> {
        if (session.getExpiresAt().isAfter(Instant.now())) {
          UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
              session.getUser(), null, List.of(new SimpleGrantedAuthority("ROLE_STAFF")));
          SecurityContextHolder.getContext().setAuthentication(auth);
        }
      });
    }
    chain.doFilter(request, response);
  }
}
