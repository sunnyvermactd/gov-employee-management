package com.gov.ems.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.gov.ems.entity.District;

@Repository
public interface DistrictRepository extends JpaRepository<District, Long> {

	Optional<District> findByCode(String code);

	@Query("SELECT d.name FROM District d WHERE d.active = true ORDER BY d.name ASC")
	List<String> findActiveDistrictNames();

	List<District> findByActiveTrueOrderByNameAsc();
	
	boolean existsByNameIgnoreCaseAndActiveTrue(String name);
}