package com.divisionvoter.center.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long clientId;

  @Column(nullable = false, length = 40)
  private String action;

  @Column(length = 40)
  private String actor;

  @Column(length = 300)
  private String detail;

  @Column(nullable = false)
  private Instant createdAt;

  @PrePersist
  void onCreate() {
    if (createdAt == null) createdAt = Instant.now();
  }

  public void setClientId(Long clientId) { this.clientId = clientId; }
  public void setAction(String action) { this.action = action; }
  public void setActor(String actor) { this.actor = actor; }
  public void setDetail(String detail) { this.detail = detail; }
}
