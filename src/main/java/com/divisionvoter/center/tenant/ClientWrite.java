package com.divisionvoter.center.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

public record ClientWrite(
    @NotBlank @Size(max = 120) String name,
    @NotNull ClientKind kind,
    @Size(max = 120) String organization,
    @Size(max = 80) String contactName,
    @Size(max = 20) String contactPhone,
    @Size(max = 120) String contactEmail,
    @Size(max = 16) String code,
    @Size(max = 500) String notes,
    LicenseWrite license,
    @Size(max = 8) String partyCode,
    @Size(max = 80) String districtName,
    @Size(max = 80) String constituencyName,
    @Size(max = 80) String mandalName,
    @Size(max = 80) String areaName,
    @Size(max = 20) String areaKind,
    @Size(max = 12) String areaCode,
    @Size(max = 80) String adminName,
    @Size(max = 15) String adminMobile,
    @Size(max = 4) String adminPin,
    List<Map<String, String>> booths,
    @Size(max = 80) String stateName,
    @Size(max = 80) String lokSabhaName
) {
}
