package com.divisionvoter.center.sync;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

public interface SyncDocumentRepository extends JpaRepository<SyncDocument, Long> {
  Optional<SyncDocument> findByClientId(Long clientId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select d from SyncDocument d where d.client.id = ?1")
  Optional<SyncDocument> lockByClientId(Long clientId);

  @Query("select coalesce(sum(d.voterCount), 0) from SyncDocument d")
  long totalVoters();
}
