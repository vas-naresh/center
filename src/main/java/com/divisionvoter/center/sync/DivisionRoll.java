package com.divisionvoter.center.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity(name = "DivisionRoll")
@Table(name = "division_rolls")
public class DivisionRoll {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 200)
  private String placeKey;

  @Column(length = 80)
  private String stateName;

  @Column(length = 80)
  private String lokSabhaName;

  @Column(length = 80)
  private String assemblyName;

  @Column(length = 80)
  private String mandalName;

  @Column(length = 80)
  private String areaName;

  @Column(length = 20)
  private String areaKind;

  @Column(length = 16)
  private String areaCode;

  @Column(nullable = false)
  private boolean configured;

  @Column(length = 20)
  private String source;

  @Column(columnDefinition = "text")
  private String boothsJson;

  @Column(columnDefinition = "text")
  private String votersJson;

  private Instant updatedAt;

  public Long getId() { return id; }
  public String getPlaceKey() { return placeKey; }
  public void setPlaceKey(String placeKey) { this.placeKey = placeKey; }
  public String getStateName() { return stateName; }
  public void setStateName(String stateName) { this.stateName = stateName; }
  public String getLokSabhaName() { return lokSabhaName; }
  public void setLokSabhaName(String lokSabhaName) { this.lokSabhaName = lokSabhaName; }
  public String getAssemblyName() { return assemblyName; }
  public void setAssemblyName(String assemblyName) { this.assemblyName = assemblyName; }
  public String getMandalName() { return mandalName; }
  public void setMandalName(String mandalName) { this.mandalName = mandalName; }
  public String getAreaName() { return areaName; }
  public void setAreaName(String areaName) { this.areaName = areaName; }
  public String getAreaKind() { return areaKind; }
  public void setAreaKind(String areaKind) { this.areaKind = areaKind; }
  public String getAreaCode() { return areaCode; }
  public void setAreaCode(String areaCode) { this.areaCode = areaCode; }
  public boolean isConfigured() { return configured; }
  public void setConfigured(boolean configured) { this.configured = configured; }
  public String getSource() { return source; }
  public void setSource(String source) { this.source = source; }
  public String getBoothsJson() { return boothsJson; }
  public void setBoothsJson(String boothsJson) { this.boothsJson = boothsJson; }
  public String getVotersJson() { return votersJson; }
  public void setVotersJson(String votersJson) { this.votersJson = votersJson; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
