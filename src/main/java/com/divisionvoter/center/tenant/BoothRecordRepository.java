package com.divisionvoter.center.tenant;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoothRecordRepository extends JpaRepository<BoothRecord, Long> {
  Optional<BoothRecord> findByClientIdAndBoothNumber(Long clientId, String boothNumber);
}
