package com.gov.ems.repository;

import com.gov.ems.entity.HomepageResource;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HomepageResourceRepository extends JpaRepository<HomepageResource, Long> {
    List<HomepageResource> findByActiveTrueOrderByDisplayOrderAscIdDesc();
    List<HomepageResource> findAllByOrderByDisplayOrderAscIdDesc();
}
