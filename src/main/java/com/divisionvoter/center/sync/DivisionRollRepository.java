package com.divisionvoter.center.sync;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DivisionRollRepository extends JpaRepository<DivisionRoll, Long> {
  Optional<DivisionRoll> findByPlaceKey(String placeKey);
  List<DivisionRoll> findAllByOrderByLokSabhaNameAscAssemblyNameAscAreaNameAsc();
  long countByConfiguredTrue();
  List<DivisionRoll> findByConfiguredTrue();
}
