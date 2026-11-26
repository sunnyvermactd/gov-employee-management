package com.gov.ems.controller.api;

import com.gov.ems.master.dto.SignupMastersResponse;
import com.gov.ems.master.service.SignupMasterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/signup-masters")
@RequiredArgsConstructor
@Tag(name = "Signup Masters", description = "Public master data used by the signup page")
public class SignupMasterRestController {
	private final SignupMasterService service;

	@GetMapping
	@Operation(summary = "Get signup dropdown masters", description = "Returns Account Type (OFFICE_ADMIN_CREATER or OFFICE_ADMIN_APPROVER), Office Type, Office and Signup OTP Channel data from PostgreSQL master tables. Pass officeType to filter offices.")
	public SignupMastersResponse getMasters(
			@Parameter(description = "Office type code used to filter offices, e.g. ZONE or UNIT") @RequestParam(required = false) String officeType) {
		return service.getSignupMasters(officeType);
	}
}
