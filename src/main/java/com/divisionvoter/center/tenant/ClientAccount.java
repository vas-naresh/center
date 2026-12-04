package com.divisionvoter.center.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "clients")
public class ClientAccount {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 16)
  private String code;

  @Column(nullable = false, length = 120)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ClientKind kind;

  @Column(nullable = false, length = 120)
  private String organization;

  @Column(length = 80)
  private String contactName;

  @Column(length = 20)
  private String contactPhone;

  @Column(length = 120)
  private String contactEmail;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ClientStatus status;

  @Column(length = 500)
  private String notes;

  @Column(length = 12)
  private String partyCode;

  @Column(length = 80)
  private String districtName;

  @Column(length = 80)
  private String constituencyName;

  @Column(length = 80)
  private String mandalName;

  @Column(length = 80)
  private String areaName;

  @Column(length = 20)
  private String areaKind;

  @Column(length = 12)
  private String areaCode;

  @Column(length = 80)
  private String adminName;

  @Column(length = 15)
  private String adminMobile;

  @Column(length = 4)
  private String adminPin;

  @Column(length = 80)
  private String adminPinHash;

  @Column(nullable = false)
  private boolean pinMustChange = true;

  @Column(length = 80)
  private String stateName;

  @Column(length = 80)
  private String lokSabhaName;

  @Column(length = 40)
  private String symbolSerial;

  @Column(length = 80)
  private String voteLine;

  @Column(columnDefinition = "text")
  private String clientPhoto;

  @Column(columnDefinition = "text")
  private String symbolImage;

  @Column(nullable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
    if (status == null) status = ClientStatus.ACTIVE;
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Instant.now();
  }

  public Long getId() { return id; }
  public String getCode() { return code; }
  public void setCode(String code) { this.code = code; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public ClientKind getKind() { return kind; }
  public void setKind(ClientKind kind) { this.kind = kind; }
  public String getOrganization() { return organization; }
  public void setOrganization(String organization) { this.organization = organization; }
  public String getContactName() { return contactName; }
  public void setContactName(String contactName) { this.contactName = contactName; }
  public String getContactPhone() { return contactPhone; }
  public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
  public String getContactEmail() { return contactEmail; }
  public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
  public ClientStatus getStatus() { return status; }
  public void setStatus(ClientStatus status) { this.status = status; }
  public String getNotes() { return notes; }
  public void setNotes(String notes) { this.notes = notes; }
  public String getPartyCode() { return partyCode; }
  public void setPartyCode(String partyCode) { this.partyCode = partyCode; }
  public String getDistrictName() { return districtName; }
  public void setDistrictName(String districtName) { this.districtName = districtName; }
  public String getConstituencyName() { return constituencyName; }
  public void setConstituencyName(String constituencyName) { this.constituencyName = constituencyName; }
  public String getMandalName() { return mandalName; }
  public void setMandalName(String mandalName) { this.mandalName = mandalName; }
  public String getAreaName() { return areaName; }
  public void setAreaName(String areaName) { this.areaName = areaName; }
  public String getAreaKind() { return areaKind; }
  public void setAreaKind(String areaKind) { this.areaKind = areaKind; }
  public String getAreaCode() { return areaCode; }
  public void setAreaCode(String areaCode) { this.areaCode = areaCode; }
  public String getAdminName() { return adminName; }
  public void setAdminName(String adminName) { this.adminName = adminName; }
  public String getAdminMobile() { return adminMobile; }
  public void setAdminMobile(String adminMobile) { this.adminMobile = adminMobile; }
  public String getAdminPin() { return adminPin; }
  public void setAdminPin(String adminPin) { this.adminPin = adminPin; }
  public String getAdminPinHash() { return adminPinHash; }
  public void setAdminPinHash(String adminPinHash) { this.adminPinHash = adminPinHash; }
  public boolean isPinMustChange() { return pinMustChange; }
  public void setPinMustChange(boolean pinMustChange) { this.pinMustChange = pinMustChange; }
  public String getStateName() { return stateName; }
  public void setStateName(String stateName) { this.stateName = stateName; }
  public String getLokSabhaName() { return lokSabhaName; }
  public void setLokSabhaName(String lokSabhaName) { this.lokSabhaName = lokSabhaName; }
  public String getSymbolSerial() { return symbolSerial; }
  public void setSymbolSerial(String symbolSerial) { this.symbolSerial = symbolSerial; }
  public String getVoteLine() { return voteLine; }
  public void setVoteLine(String voteLine) { this.voteLine = voteLine; }
  public String getClientPhoto() { return clientPhoto; }
  public void setClientPhoto(String clientPhoto) { this.clientPhoto = clientPhoto; }
  public String getSymbolImage() { return symbolImage; }
  public void setSymbolImage(String symbolImage) { this.symbolImage = symbolImage; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getUpdatedAt() { return updatedAt; }
}
