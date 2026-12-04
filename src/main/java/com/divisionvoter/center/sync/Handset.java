package com.divisionvoter.center.sync;

import com.divisionvoter.center.tenant.ClientAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "handsets", uniqueConstraints = @UniqueConstraint(columnNames = {"client_id", "device_id"}))
public class Handset {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "client_id")
  private ClientAccount client;

  @Column(name = "device_id", nullable = false, length = 64)
  private String deviceId;

  @Column(nullable = false)
  private Instant lastSeenAt;

  public Long getId() { return id; }
  public ClientAccount getClient() { return client; }
  public void setClient(ClientAccount client) { this.client = client; }
  public String getDeviceId() { return deviceId; }
  public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
  public Instant getLastSeenAt() { return lastSeenAt; }
  public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}
