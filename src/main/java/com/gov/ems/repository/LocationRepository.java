package com.gov.ems.repository;
import java.util.List; import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.gov.ems.entity.Location;
public interface LocationRepository extends JpaRepository<Location, Long> {
 Optional<Location> findByLocationCode(String code);
 Optional<Location> findByLocationNameIgnoreCase(String name);
 List<Location> findByActiveTrueOrderByLocationNameAsc();
}
