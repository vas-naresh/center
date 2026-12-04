package com.divisionvoter.center.staff;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "staff_sessions")
public class StaffSession {
  @Id
  @Column(length = 80)
  private String token;

  @ManyToOne(fetch = FetchType.EAGER, optional = false)
  @JoinColumn(name = "user_id")
  private StaffUser user;

  @Column(nullable = false)
  private Instant expiresAt;

  public String getToken() { return token; }
  public void setToken(String token) { this.token = token; }
  public StaffUser getUser() { return user; }
  public void setUser(StaffUser user) { this.user = user; }
  public Instant getExpiresAt() { return expiresAt; }
  public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
