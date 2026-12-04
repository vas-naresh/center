package com.divisionvoter.center.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "booth_records", uniqueConstraints = @UniqueConstraint(columnNames = {"clientId", "boothNumber"}))
public class BoothRecord {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long clientId;

  @Column(nullable = false, length = 20)
  private String boothNumber;

  @Column(nullable = false, length = 160)
  private String boothName;

  @Column(nullable = false, length = 20)
  private String status;

  private Instant deletedAt;

  @Column(nullable = false)
  private Instant updatedAt;

  public Long getClientId() { return clientId; }
  public void setClientId(Long clientId) { this.clientId = clientId; }
  public String getBoothNumber() { return boothNumber; }
  public void setBoothNumber(String boothNumber) { this.boothNumber = boothNumber; }
  public String getBoothName() { return boothName; }
  public void setBoothName(String boothName) { this.boothName = boothName; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public Instant getDeletedAt() { return deletedAt; }
  public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
  public Instant getUpdatedAt() { return updatedAt; }
  public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
