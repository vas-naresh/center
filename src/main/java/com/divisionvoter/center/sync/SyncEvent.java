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
import java.time.Instant;

@Entity
@Table(name = "sync_events")
public class SyncEvent {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "client_id")
  private ClientAccount client;

  @Column(nullable = false, length = 20)
  private String action;

  @Column(length = 64)
  private String deviceId;

  @Column(length = 160)
  private String detail;

  @Column(nullable = false)
  private Instant createdAt;

  public Long getId() { return id; }
  public ClientAccount getClient() { return client; }
  public void setClient(ClientAccount client) { this.client = client; }
  public String getAction() { return action; }
  public void setAction(String action) { this.action = action; }
  public String getDeviceId() { return deviceId; }
  public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
  public String getDetail() { return detail; }
  public void setDetail(String detail) { this.detail = detail; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
