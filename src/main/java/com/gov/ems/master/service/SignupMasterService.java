package com.gov.ems.master.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.master.dto.SignupMastersResponse;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.entity.DepartmentDesignation;
import com.gov.ems.master.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SignupMasterService {
	private final OfficeTypeMasterRepository officeTypes;
	private final OfficeMasterRepository offices;
	private final AccountTypeMasterRepository accountTypes;
	private final SignupOtpChannelMasterRepository otpChannels;
	private final DepartmentDesignationRepository departmentDesignations;

	@Transactional(readOnly = true)
	public SignupMastersResponse getSignupMasters(String officeTypeCode) {
		var types = officeTypes.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
				.map(x -> SignupMastersResponse.OfficeTypeOption.builder().id(x.getId()).code(x.getCode())
						.name(x.getName()).build())
				.toList();
		var os = (officeTypeCode == null || officeTypeCode.isBlank()
				? offices.findByActiveTrueOrderByDisplayOrderAscOfficeNameAsc()
				: offices.findByOfficeType_CodeAndActiveTrueOrderByDisplayOrderAscOfficeNameAsc(officeTypeCode))
				.stream().map(this::officeOption).toList();
		var ats = accountTypes.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
				.filter(x -> Set.of(RoleCode.OFFICE_ADMIN_CREATER.name(), RoleCode.OFFICE_ADMIN_APPROVER.name(),
						RoleCode.DEPARTMENT_ADMIN.name()).contains(x.getRoleCode()))
				.map(x -> SignupMastersResponse.AccountTypeOption.builder().id(x.getId()).code(x.getCode())
						.name(x.getName()).roleCode(x.getRoleCode()).build())
				.toList();
		var ds = departmentDesignations.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
				.map(x -> SignupMastersResponse.DesignationOption.builder().id(x.getId()).code(x.getCode())
						.name(x.getName()).build())
				.toList();
		var otps = otpChannels.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
				.map(x -> SignupMastersResponse.OtpChannelOption.builder().id(x.getId()).code(x.getCode())
						.name(x.getName()).build())
				.toList();
		return SignupMastersResponse.builder().officeTypes(types).offices(os).accountTypes(ats).designations(ds)
				.otpChannels(otps).build();
	}

	private SignupMastersResponse.OfficeOption officeOption(OfficeMaster x) {
		return SignupMastersResponse.OfficeOption.builder().id(x.getId()).officeCode(x.getOfficeCode())
				.officeName(x.getOfficeName()).officeTypeId(x.getOfficeType().getId())
				.officeTypeCode(x.getOfficeType().getCode()).build();
	}

	@Transactional(readOnly = true)
	public void validateSignupMasters(String officeType, String officeName, String role, String otpChannel,
			String designation) {
		String roleCode = role == null ? RoleCode.OFFICE_ADMIN_CREATER.name() : role.trim().toUpperCase(Locale.ROOT);
		if (!Set.of(RoleCode.OFFICE_ADMIN_CREATER.name(), RoleCode.OFFICE_ADMIN_APPROVER.name(),
				RoleCode.DEPARTMENT_ADMIN.name()).contains(roleCode))
			throw new BusinessValidationException(
					"Only OFFICE_ADMIN_CREATER, OFFICE_ADMIN_APPROVER or Department Admin account types are allowed for public signup.");
		if (accountTypes.findByRoleCodeAndActiveTrue(roleCode).isEmpty())
			throw new BusinessValidationException("Please select a valid account type.");
		String channel = otpChannel == null ? "SMS" : otpChannel.trim().toUpperCase(Locale.ROOT);
		if (otpChannels.findByCodeAndActiveTrue(channel).isEmpty())
			throw new BusinessValidationException("Please select a valid OTP channel.");
		if (roleCode.equals(RoleCode.DEPARTMENT_ADMIN.name())) {
			if (designation == null || designation.isBlank()
					|| departmentDesignations.findByNameAndActiveTrue(designation.trim()).isEmpty())
				throw new BusinessValidationException("Please select a valid Department Designation.");
			return;
		}
		if (officeType == null || officeName == null || officeName.isBlank()
				|| offices.findByOfficeType_CodeAndOfficeNameAndActiveTrue(officeType, officeName).isEmpty())
			throw new BusinessValidationException("Please select a valid office.");
		if (officeTypes.findByCodeAndActiveTrue(officeType).isEmpty())
			throw new BusinessValidationException("Please select a valid office type.");
	}
}
