package com.divisionvoter.center.config;

import com.divisionvoter.center.staff.StaffUser;
import com.divisionvoter.center.staff.StaffUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Conditional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Conditional(CenterRole.class)
public class SeedData implements CommandLineRunner {
  private final StaffUserRepository users;
  private final PasswordEncoder encoder;
  private final String username;
  private final String password;
  private final String displayName;

  public SeedData(StaffUserRepository users, PasswordEncoder encoder,
                  @Value("${dvm.staff-username}") String username,
                  @Value("${dvm.staff-password}") String password,
                  @Value("${dvm.staff-name}") String displayName) {
    this.users = users;
    this.encoder = encoder;
    this.username = username;
    this.password = password;
    this.displayName = displayName;
  }

  @Override
  public void run(String... args) {
    if (users.count() > 0) return;
    StaffUser user = new StaffUser();
    user.setUsername(username.trim());
    user.setPasswordHash(encoder.encode(password));
    user.setDisplayName(displayName);
    users.save(user);
  }
}
