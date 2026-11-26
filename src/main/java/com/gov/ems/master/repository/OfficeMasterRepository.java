package com.gov.ems.master.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gov.ems.master.entity.OfficeMaster;

public interface OfficeMasterRepository extends JpaRepository<OfficeMaster, Long> {
	List<OfficeMaster> findByActiveTrueOrderByDisplayOrderAscOfficeNameAsc();

	List<OfficeMaster> findByOfficeType_CodeAndActiveTrueOrderByDisplayOrderAscOfficeNameAsc(String code);

	Optional<OfficeMaster> findByOfficeType_CodeAndOfficeNameAndActiveTrue(String typeCode, String officeName);

	List<OfficeMaster> findByActiveTrueOrderByOfficeNameAsc();
}
