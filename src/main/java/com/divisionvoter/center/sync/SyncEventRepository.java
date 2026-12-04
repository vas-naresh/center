package com.divisionvoter.center.sync;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncEventRepository extends JpaRepository<SyncEvent, Long> {
  @EntityGraph(attributePaths = "client")
  List<SyncEvent> findTop20ByOrderByCreatedAtDesc();

  List<SyncEvent> findTop30ByClientIdOrderByCreatedAtDesc(Long clientId);

  long countByCreatedAtGreaterThanEqualAndActionIn(Instant from, List<String> actions);
}
