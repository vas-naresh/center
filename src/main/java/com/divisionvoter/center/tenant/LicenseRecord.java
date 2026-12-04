package com.divisionvoter.center.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "licenses")
public class LicenseRecord {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "client_id")
  private ClientAccount client;

  @Column(nullable = false, unique = true, length = 24)
  private String licenseKey;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private LicensePlan plan;

  @Column(nullable = false)
  private int maxPhones;

  @Column(nullable = false)
  private LocalDate validFrom;

  @Column(nullable = false)
  private LocalDate validUntil;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private LicenseStatus status;

  @Column(nullable = false)
  private Instant createdAt;

  @PrePersist
  void onCreate() {
    createdAt = Instant.now();
    if (status == null) status = LicenseStatus.ACTIVE;
  }

  public Long getId() { return id; }
  public ClientAccount getClient() { return client; }
  public void setClient(ClientAccount client) { this.client = client; }
  public String getLicenseKey() { return licenseKey; }
  public void setLicenseKey(String licenseKey) { this.licenseKey = licenseKey; }
  public LicensePlan getPlan() { return plan; }
  public void setPlan(LicensePlan plan) { this.plan = plan; }
  public int getMaxPhones() { return maxPhones; }
  public void setMaxPhones(int maxPhones) { this.maxPhones = maxPhones; }
  public LocalDate getValidFrom() { return validFrom; }
  public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }
  public LocalDate getValidUntil() { return validUntil; }
  public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }
  public LicenseStatus getStatus() { return status; }
  public void setStatus(LicenseStatus status) { this.status = status; }
  public Instant getCreatedAt() { return createdAt; }
}
