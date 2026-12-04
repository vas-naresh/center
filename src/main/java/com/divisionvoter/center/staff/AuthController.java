package com.divisionvoter.center.staff;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import com.divisionvoter.center.config.CenterRole;
import java.util.Map;
import org.springframework.context.annotation.Conditional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@Conditional(CenterRole.class)
public class AuthController {
  private final StaffUserRepository users;
  private final StaffSessionRepository sessions;
  private final PasswordEncoder encoder;
  private final SecureRandom random = new SecureRandom();

  public AuthController(StaffUserRepository users, StaffSessionRepository sessions, PasswordEncoder encoder) {
    this.users = users;
    this.sessions = sessions;
    this.encoder = encoder;
  }

  @PostMapping("/login")
  public Map<String, String> login(@RequestBody Map<String, String> body) {
    String username = body.getOrDefault("username", "").trim();
    String password = body.getOrDefault("password", "");
    StaffUser user = users.findByUsername(username)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown staff login"));
    if (!encoder.matches(password, user.getPasswordHash())) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong password");
    }
    byte[] bytes = new byte[24];
    random.nextBytes(bytes);
    StaffSession session = new StaffSession();
    session.setToken(HexFormat.of().formatHex(bytes));
    session.setUser(user);
    session.setExpiresAt(Instant.now().plus(14, ChronoUnit.DAYS));
    sessions.save(session);
    return Map.of("token", session.getToken(), "name", user.getDisplayName());
  }

  @GetMapping("/me")
  public Map<String, String> me() {
    StaffUser user = current();
    return Map.of("name", user.getDisplayName(), "username", user.getUsername());
  }

  @PostMapping("/logout")
  public Map<String, Boolean> logout(@RequestHeader(value = "Authorization", required = false) String header) {
    if (header != null && header.startsWith("Bearer ")) sessions.deleteById(header.substring(7));
    return Map.of("ok", true);
  }

  private StaffUser current() {
    Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    if (principal instanceof StaffUser user) return user;
    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in again");
  }
}
