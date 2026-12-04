package com.divisionvoter.center.tenant;

import java.time.LocalDate;

public record LicenseWrite(LicensePlan plan, Integer maxPhones, LocalDate validFrom, LocalDate validUntil) {
}
