package com.divisionvoter.center.sync;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HandsetRepository extends JpaRepository<Handset, Long> {
  Optional<Handset> findByClientIdAndDeviceId(Long clientId, String deviceId);
  long countByClientId(Long clientId);
  List<Handset> findByClientIdOrderByLastSeenAtDesc(Long clientId);
}
