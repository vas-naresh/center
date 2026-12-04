package com.divisionvoter.center.tenant;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientRepository extends JpaRepository<ClientAccount, Long> {
  Optional<ClientAccount> findByCode(String code);
  boolean existsByCode(String code);
  long countByStatus(ClientStatus status);
  long countByKind(ClientKind kind);
  List<ClientAccount> findAllByOrderByCreatedAtDesc();
}
