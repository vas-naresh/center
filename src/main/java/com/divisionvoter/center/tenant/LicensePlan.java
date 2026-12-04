package com.divisionvoter.center.tenant;

public enum LicensePlan {
  STARTER(5),
  CAMPAIGN(25),
  UNLIMITED(500);

  private final int defaultPhones;

  LicensePlan(int defaultPhones) {
    this.defaultPhones = defaultPhones;
  }

  public int defaultPhones() {
    return defaultPhones;
  }
}
