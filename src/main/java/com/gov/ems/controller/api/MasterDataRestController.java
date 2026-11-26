package com.gov.ems.controller.api;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gov.ems.entity.Caste;
import com.gov.ems.entity.Designation;
import com.gov.ems.entity.Location;
import com.gov.ems.entity.Skill;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.CasteRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.LocationRepository;
import com.gov.ems.repository.SkillRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;

@Log4j2
@RestController
@RequestMapping("/api/masters")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','SUPER_ADMIN')")
public class MasterDataRestController {
	private final DesignationRepository designations;
	private final CasteRepository castes;
	private final OfficeMasterRepository offices;
	private final LocationRepository locations;
	private final SkillRepository skills;

//	@GetMapping("/designations")
//	public List<Designation> designations() {
//		return designations.findByActiveTrueOrderByDisplayOrderAscNameAsc();
//	}
//
//	@GetMapping("/castes")
//	public List<Caste> castes() {
//		return castes.findByActiveTrueOrderByDisplayOrderAscNameAsc();
//	}
//
//	@GetMapping("/offices")
//	public List<OfficeMaster> offices() {
//		log.info("Fetching all active offices");
//		return offices.findByActiveTrueOrderByOfficeNameAsc();
//	}
//
//	@GetMapping("/locations")
//	public List<Location> locations() {
//		return locations.findByActiveTrueOrderByLocationNameAsc();
//	}
//
//	@GetMapping("/skills")
//	public List<Skill> skills() {
//		return skills.findByActiveTrueOrderByDisplayOrderAscNameAsc();
//	}

}
