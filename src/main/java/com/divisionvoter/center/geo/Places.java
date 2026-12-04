package com.divisionvoter.center.geo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

public final class Places {
  private Places() {}

  @Entity(name = "LokSabha")
  @Table(name = "lok_sabhas")
  public static class LokSabha {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 80)
    private String name;
    @Column(nullable = false, unique = true, length = 8)
    private String code;

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
  }

  @Entity(name = "District")
  @Table(name = "districts")
  public static class District {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 80)
    private String name;

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
  }

  @Entity(name = "Constituency")
  @Table(name = "constituencies")
  public static class Constituency {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long districtId;
    @Column(nullable = false, length = 80)
    private String name;
    private Long lokSabhaId;

    public Long getId() { return id; }
    public Long getDistrictId() { return districtId; }
    public void setDistrictId(Long districtId) { this.districtId = districtId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getLokSabhaId() { return lokSabhaId; }
    public void setLokSabhaId(Long lokSabhaId) { this.lokSabhaId = lokSabhaId; }
  }

  @Entity(name = "Mandal")
  @Table(name = "mandals")
  public static class Mandal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long constituencyId;
    @Column(nullable = false, length = 80)
    private String name;

    public Long getId() { return id; }
    public Long getConstituencyId() { return constituencyId; }
    public void setConstituencyId(Long constituencyId) { this.constituencyId = constituencyId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
  }

  @Entity(name = "LocalArea")
  @Table(name = "local_areas")
  public static class LocalArea {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long mandalId;
    @Column(nullable = false, length = 20)
    private String kind;
    @Column(nullable = false, length = 80)
    private String name;
    @Column(nullable = false, length = 12)
    private String code;

    public Long getId() { return id; }
    public Long getMandalId() { return mandalId; }
    public void setMandalId(Long mandalId) { this.mandalId = mandalId; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
  }

  @Entity(name = "Party")
  @Table(name = "parties")
  public static class Party {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(nullable = false, unique = true, length = 8)
    private String code;
    @Column(length = 80)
    private String symbol;

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
  }
}
