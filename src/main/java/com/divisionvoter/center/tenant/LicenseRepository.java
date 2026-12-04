package com.divisionvoter.center.tenant;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseRepository extends JpaRepository<LicenseRecord, Long> {
  List<LicenseRecord> findByClientIdOrderByCreatedAtDesc(Long clientId);
  Optional<LicenseRecord> findFirstByClientIdOrderByCreatedAtDesc(Long clientId);
  List<LicenseRecord> findAllByOrderByCreatedAtDesc();
  long countByStatusAndValidUntilGreaterThanEqualAndValidFromLessThanEqual(
      LicenseStatus status, LocalDate until, LocalDate from);
  List<LicenseRecord> findByStatusAndValidUntilBetweenOrderByValidUntilAsc(
      LicenseStatus status, LocalDate from, LocalDate until);
}
