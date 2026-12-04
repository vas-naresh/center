package com.divisionvoter.center.sync;

import com.divisionvoter.center.tenant.ClientAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sync_documents")
public class SyncDocument {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "client_id", unique = true)
  private ClientAccount client;

  @Column(nullable = false)
  private int rev;

  @Column(nullable = false, columnDefinition = "text")
  private String stateJson;

  @Column(nullable = false)
  private int voterCount;

  @Column(nullable = false)
  private int boothCount;

  @Column(nullable = false)
  private int volunteerCount;

  @Column(length = 120)
  private String divisionName;

  @Column(nullable = false)
  private Instant updatedAt;

  public Long getId() { return id; }
  public ClientAccount getClient() { return client; }
  public void setClient(ClientAccount client) { this.client = client; }
  public int getRev() { return rev; }
  public void setRev(int rev) { this.rev = rev; }
  public String getStateJson() { return stateJson; }
  public void setStateJson(String stateJson) { this.stateJson = stateJson; }
  public int getVoterCount() { return voterCount; }
  public void setVoterCount(int voterCount) { this.voterCount = voterCount; }
  public int getBoothCount() { return boothCount; }
  public void setBoothCount(int boothCount) { this.boothCount = boothCount; }
  public int getVolunteerCount() { return volunteerCount; }
  public void setVolunteerCount(int volunteerCount) { this.volunteerCount = volunteerCount; }
  public String getDivisionName() { return divisionName; }
  public void setDivisionName(String divisionName) { this.divisionName = divisionName; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
