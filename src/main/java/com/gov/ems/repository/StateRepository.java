package com.gov.ems.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.gov.ems.entity.State;

@Repository
public interface StateRepository extends JpaRepository<State, Long> {


	Optional<State> findByCode(String code);

	@Query("SELECT s.name FROM State s WHERE s.active = true ORDER BY s.name ASC")
	List<String> findActiveStateNames();
	
	List<State> findByActiveTrueOrderByNameAsc();
	
	boolean existsByNameIgnoreCaseAndActiveTrue(String name);
}
