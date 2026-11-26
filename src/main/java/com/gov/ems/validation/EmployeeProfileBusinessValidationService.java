package com.gov.ems.validation;

import com.gov.ems.dto.employee.*;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.repository.DistrictRepository;
import com.gov.ems.repository.StateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class EmployeeProfileBusinessValidationService {

	private final StateRepository stateRepository;
	private final DistrictRepository districtRepository;

	private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z. ]{1,30}$");
	private static final Pattern MOBILE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");
	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
	private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");
	private static final Pattern PRAN_PATTERN = Pattern.compile("^[0-9]{12}$");
	private static final Pattern PIN_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");

	public void validateAndNormalize(EmployeeProfileRequest r) {
		if (r == null)
			throw new BusinessValidationException("Employee profile request is required.");

		r.setFullName(normalizeRequired(r.getFullName(), "Full Name"));
		validateName(r.getFullName(), "Full Name", true);

		validateDateOfBirth(r.getDateOfBirth());
		validateEmail(r.getEmail(), "Email Address");
		validateMobile(r.getMobileNo(), "Mobile Number", true);
		if (r.getPwbd() == null)
			throw new BusinessValidationException("Person with Benchmark Disability (PwBD) selection is required.");
		validateMobile(r.getAlternateMobileNo(), "Alternate Mobile Number", false);
		if (StringUtils.hasText(r.getAlternateMobileNo()) && r.getAlternateMobileNo().equals(r.getMobileNo())) {
			throw new BusinessValidationException("Alternate Mobile Number cannot be same as Mobile Number.");
		}
		validateEmail(r.getPersonalEmail(), "Personal Email");
		validateEmail(r.getOfficialEmail(), "Official Email");

		r.setPanNumber(normalizeUpper(r.getPanNumber()));
		r.setPranNumber(normalizeDigits(r.getPranNumber()));
		validatePan(r.getPanNumber(), true);
		validatePran(r.getPranNumber());

		validateName(r.getFatherName(), "Father's Name", false);
		validateName(r.getMotherName(), "Mother's Name", false);
		validateName(r.getSpouseName(), "Spouse Name", false);
		validateDistinctNames(r);

		if (r.getDesignationId() == null)
			throw new BusinessValidationException("Designation is required.");
		if (r.getOfficeId() == null)
			throw new BusinessValidationException("Office / Current Posting is required.");
		if (r.getCasteId() == null)
			throw new BusinessValidationException("Caste is required.");
		if (r.getGender() == null)
			throw new BusinessValidationException("Gender is required.");
		if (r.getEmploymentStatus() == null)
			throw new BusinessValidationException("Employment Status is required.");

		if (!StringUtils.hasText(r.getAddress()) || r.getAddress().trim().length() > 100) {
			throw new BusinessValidationException("Address is required and cannot exceed 100 characters.");
		}
		r.setAddress(r.getAddress().trim());

		r.setState(StringUtils.hasText(r.getState()) ? r.getState().trim() : "ASSAM");
		validateStateAndDistrict(r.getState(), r.getDistrict());
		validatePinCode(r.getPinCode());
		validateJoiningAndRetirement(r);
	//	validateEmergencyContact(r.getEmergencyContact());

		validateRepeatableSections(r);
	}

	/**
	 * Validation used by the Personal Information wizard step. It deliberately does
	 * not validate Identity or Current Posting fields because those are maintained
	 * by their dedicated wizard steps.
	 */
	public void validatePersonalInformation(EmployeeProfileRequest r) {
		if (r == null)
			throw new BusinessValidationException("Employee profile request is required.");
		r.setFullName(normalizeRequired(r.getFullName(), "Full Name"));
		validateName(r.getFullName(), "Full Name", true);
		validateDateOfBirth(r.getDateOfBirth());
		if (r.getGender() == null)
			throw new BusinessValidationException("Gender is required.");
		validateMobile(r.getMobileNo(), "Mobile Number", true);
		validateEmail(r.getEmail(), "Email Address");
		validateEmail(r.getPersonalEmail(), "Personal Email");
		validateEmail(r.getOfficialEmail(), "Official Email");
		if (r.getAlternateMobileNo() != null && StringUtils.hasText(r.getAlternateMobileNo())) {
			validateMobile(r.getAlternateMobileNo(), "Alternate Mobile Number", false);
			if (r.getAlternateMobileNo().equals(r.getMobileNo())) {
				throw new BusinessValidationException("Alternate Mobile Number cannot be same as Mobile Number.");
			}
		}
		if (r.getJoiningDate() == null)
			throw new BusinessValidationException("Joining Date is required.");
		if (!r.getJoiningDate().isAfter(r.getDateOfBirth()))
			throw new BusinessValidationException("Joining Date must be after Date of Birth.");
		LocalDate retirement = calculateRetirementDate(r.getDateOfBirth());
		r.setRetirementDate(retirement);
		if (!r.getJoiningDate().isBefore(retirement))
			throw new BusinessValidationException("Joining Date must be before Retirement Date.");
		if (r.getCasteId() != null && r.getCasteId() < 1)
			throw new BusinessValidationException("Invalid Caste.");
		if (!Boolean.TRUE.equals(r.getPwbd())) {
			r.setDisabilityType(null);
			r.setDisabilityPercentage(null);
			r.setUdidNumber(null);
		} else {
			if (!StringUtils.hasText(r.getDisabilityType()))
				throw new BusinessValidationException("Type of Disability is required when PwBD is Yes.");
			if (r.getDisabilityPercentage() == null || r.getDisabilityPercentage() < 40 || r.getDisabilityPercentage() > 100)
				throw new BusinessValidationException("Disability Percentage must be between 40 and 100.");
		}


	}

	public void validateAddressAndEmergencyContact(AddressEmergencyContactRequest r) {
		if (r == null) {
			throw new BusinessValidationException("Address & Emergency Contact request is required.");
		}
		if (!StringUtils.hasText(r.getAddress()) || r.getAddress().trim().length() > 255) {
			throw new BusinessValidationException("Address is required and cannot exceed 255 characters.");
		}
		r.setAddress(r.getAddress().trim());
		r.setState(StringUtils.hasText(r.getState()) ? r.getState().trim() : null);
		r.setDistrict(StringUtils.hasText(r.getDistrict()) ? r.getDistrict().trim() : null);
		r.setPinCode(StringUtils.hasText(r.getPinCode()) ? r.getPinCode().trim() : null);
		if (StringUtils.hasText(r.getEmergencyContact())) {
			r.setEmergencyContact(r.getEmergencyContact().trim());
		}
		validateStateAndDistrict(r.getState(), r.getDistrict());
		validatePinCode(r.getPinCode());
        boolean hasExtra = StringUtils.hasText(r.getAdditionalAddressType()) || StringUtils.hasText(r.getAdditionalAddress())
                || StringUtils.hasText(r.getAdditionalState()) || StringUtils.hasText(r.getAdditionalDistrict())
                || StringUtils.hasText(r.getAdditionalPinCode());
        if (hasExtra) {
            if (!java.util.Set.of("PERMANENT", "TEMPORARY").contains(r.getAdditionalAddressType()))
                throw new BusinessValidationException("Select Permanent or Temporary for the additional address.");
            if (!StringUtils.hasText(r.getAdditionalAddress()))
                throw new BusinessValidationException("Enter the Permanent/Temporary address.");
            r.setAdditionalAddress(r.getAdditionalAddress().trim());
            if (r.getAdditionalAddress().length() > 255)
                throw new BusinessValidationException("Permanent/Temporary address cannot exceed 255 characters.");
            validateStateAndDistrict(r.getAdditionalState(), r.getAdditionalDistrict());
            validatePinCode(r.getAdditionalPinCode());
        }
	}

	public void validateDateOfBirth(LocalDate dob) {
		if (dob == null)
			throw new BusinessValidationException("Date of Birth is required.");
		LocalDate today = LocalDate.now();
		if (dob.isAfter(today.minusYears(18))) {
			throw new BusinessValidationException("Employee must be at least 18 years old.");
		}
		if (dob.isBefore(today.minusYears(70))) {
			throw new BusinessValidationException("Employee age cannot be more than 70 years.");
		}
	}

	/**
	 * Calculates the statutory retirement date.
	 *
	 * The employee retires on the last calendar day of the month in which
	 * the employee completes 60 years. If the 60th birthday is the first
	 * day of a month, retirement is moved to the last day of the previous
	 * month.
	 */
	public LocalDate calculateRetirementDate(LocalDate dob) {
		validateDateOfBirth(dob);
		LocalDate sixtiethBirthday = dob.plusYears(60);

		if (sixtiethBirthday.getDayOfMonth() == 1) {
			return sixtiethBirthday.withDayOfMonth(1).minusDays(1);
		}

		return sixtiethBirthday.withDayOfMonth(sixtiethBirthday.lengthOfMonth());
	}

	public void validateRetirementDate(LocalDate dob, LocalDate retirementDate) {
		LocalDate expected = calculateRetirementDate(dob);
		if (retirementDate == null || !expected.equals(retirementDate)) {
			throw new BusinessValidationException(
					"Retirement Date must be the last day of the applicable retirement month: " + expected + ".");
		}
	}

	public void validateIdentity(String pan, String gpf, String pran) {
		validatePan(normalizeUpper(pan), true);
		validatePran(pran);
	}

	public void validateRetirementUpdate(LocalDate dob, LocalDate retirementDate) {
		validateRetirementDate(dob, retirementDate);
	}

	public void validateCurrentPosting(EmployeeServiceHistoryRequest r, LocalDate joiningDate,
			LocalDate retirementDate) {
		if (r == null)
			throw new BusinessValidationException("Current Posting is required.");
		if (r.getDesignationId() == null)
			throw new BusinessValidationException("Designation is required for Current Posting.");
		if (r.getOfficeId() == null)
			throw new BusinessValidationException("Office is required for Current Posting.");
		validateDateRange("Current Posting", r.getFromDate(), r.getToDate());
		validateWithinEmployment("Current Posting", r.getFromDate(), r.getToDate(), joiningDate, retirementDate);
		if (r.getOrderDate() != null && r.getFromDate() != null && r.getOrderDate().isAfter(r.getFromDate())) {
			throw new BusinessValidationException("Current Posting Order Date cannot be after the posting start date.");
		}
	}

	public void validateServiceHistory(EmployeeServiceHistoryRequest r, LocalDate joiningDate,
			LocalDate retirementDate) {
		if (r == null)
			throw new BusinessValidationException("Service History record is required.");
		if (r.getDesignationId() == null)
			throw new BusinessValidationException("Service History Designation is required.");
		if (r.getOfficeId() == null)
			throw new BusinessValidationException("Service History Office is required.");
		// Location is optional for every office type in posting/transfer history.
		validateDateRange("Service History", r.getFromDate(), r.getToDate());
		validateWithinEmployment("Service History", r.getFromDate(), r.getToDate(), joiningDate, retirementDate);
		if (r.getOrderDate() != null && r.getFromDate() != null && r.getOrderDate().isAfter(r.getFromDate())) {
			throw new BusinessValidationException("Service History Order Date cannot be after the service start date.");
		}
		validateMax(r.getOrderNumber(), 50, "Service History Order Number");
		validateMax(r.getRemarks(), 500, "Service History Remarks");
	}

	private boolean isLocationOptionalForTransfer(String officeTypeCode) {
		if (!StringUtils.hasText(officeTypeCode)) return false;
		String code = officeTypeCode.trim().replace('-', '_').replace(' ', '_').toUpperCase();
		return "APPELLATE".equals(code) || "HEAD_OFFICE".equals(code) || "HEADOFFICE".equals(code);
	}

	public void validateSalaryHistory(EmployeeSalaryRequest r, LocalDate joiningDate, LocalDate retirementDate) {
		if (r == null)
			throw new BusinessValidationException("Salary History record is required.");
		if (r.getBasicPay() == null)
			throw new BusinessValidationException("Basic Pay is required.");
		if (r.getBasicPay().compareTo(new java.math.BigDecimal("8000")) < 0 || r.getBasicPay().compareTo(new java.math.BigDecimal("800000")) > 0)
			throw new BusinessValidationException("Basic Pay must be between 8,000 and 8,00,000.");
		if (r.getGradePay() != null && (r.getGradePay().compareTo(new java.math.BigDecimal("2000")) < 0 || r.getGradePay().compareTo(new java.math.BigDecimal("800000")) > 0))
			throw new BusinessValidationException("Grade Pay must be between 2,000 and 8,00,000.");
		validateDateRange("Salary History", r.getEffectiveFrom(), r.getEffectiveTo());
		validateWithinEmployment("Salary History", r.getEffectiveFrom(), r.getEffectiveTo(), joiningDate,
				retirementDate);
		validateMax(r.getPayScale(), 100, "Pay Scale");
		validateMax(r.getPayLevel(), 50, "Pay Level");
		validateMax(r.getRemarks(), 500, "Salary History Remarks");
	}

	public void validateQualification(EmployeeQualificationRequest r) {
		validateQualification(r, null, null, null);
	}

	public void validateQualification(EmployeeQualificationRequest r, LocalDate joiningDate, LocalDate retirementDate) {
		validateQualification(r, joiningDate, retirementDate, null);
	}

	public void validateQualification(EmployeeQualificationRequest r, LocalDate joiningDate, LocalDate retirementDate, LocalDate dateOfBirth) {
		if (r == null)
			throw new BusinessValidationException("Qualification record is required.");
		if (!StringUtils.hasText(r.getQualificationName()))
			throw new BusinessValidationException("Qualification Name is required.");
		validateMax(r.getQualificationName(), 30, "Qualification Name");
		validateMax(r.getQualificationType(), 25, "Qualification Type");
		validateMax(r.getSpecialization(), 25, "Specialization");
		validateMax(r.getBoardUniversity(), 50, "Board / University");
		validateMax(r.getGrade(), 5, "Grade");
		validateMax(r.getRollNumber(), 15, "Roll Number");
		if (r.getPassingYear() != null
				&& (r.getPassingYear() < 1955 || r.getPassingYear() > 2080)) {
			throw new BusinessValidationException("Passing Year must be between 1955 and 2080.");
		}
		if (r.getStartDate() != null || r.getEndDate() != null) {
			validateDateRange("Qualification", r.getStartDate(), r.getEndDate());
		}
		validateStartAfterBirth("Qualification Start Date", r.getStartDate(), dateOfBirth);
		if (r.getPercentage() != null && (r.getPercentage().doubleValue() < 33 || r.getPercentage().doubleValue() > 100)) {
			throw new BusinessValidationException("Percentage must be between 33 and 100.");
		}
	}

	public void validateTraining(EmployeeTrainingRequest r) {
		validateTraining(r, null, null, null);
	}

	public void validateTraining(EmployeeTrainingRequest r, LocalDate joiningDate, LocalDate retirementDate) {
		validateTraining(r, joiningDate, retirementDate, null);
	}

	public void validateTraining(EmployeeTrainingRequest r, LocalDate joiningDate, LocalDate retirementDate, LocalDate dateOfBirth) {
		if (r == null)
			throw new BusinessValidationException("Training record is required.");
		if (!StringUtils.hasText(r.getTrainingName()))
			throw new BusinessValidationException("Training Name is required.");
		validateMax(r.getTrainingName(), 30, "Training Name");
		validateMax(r.getTrainingType(), 25, "Training Type");
		validateMax(r.getTrainingInstitute(), 100, "Training Institute / Provider");
		validateMax(r.getCertificateNumber(), 20, "Certificate Number");
		validateMax(r.getRemarks(), 500, "Training Remarks");
		if (r.getFromDate() != null || r.getToDate() != null) {
			validateDateRange("Training", r.getFromDate(), r.getToDate());
		}
		validateStartAfterBirth("Training From Date", r.getFromDate(), dateOfBirth);
	}

	public void validateSkill(EmployeeSkillRequest r) {
		if (r == null || r.getSkillId() == null)
			throw new BusinessValidationException("Skill is required.");
		if (r.getYearsOfExperience() != null && r.getYearsOfExperience().signum() < 0) {
			throw new BusinessValidationException("Years of Experience cannot be negative.");
		}
		validateMax(r.getSkillLevel(), 50, "Skill Level");
        if (r.getOtherSkill() != null && r.getOtherSkill().trim().length() > 200) throw new BusinessValidationException("Other Skill cannot exceed 200 characters.");
	}

	public void validateDocument(EmployeeDocumentRequest r) {
		if (r == null || r.getFile() == null || r.getFile().isEmpty())
			return;
		if (r.getDocumentType() == null || r.getDocumentType().isBlank())
			throw new BusinessValidationException("Document Type is required.");
		validateMax(r.getDocumentName(), 150, "Document Name");
		validateMax(r.getDocumentNumber(), 100, "Document Number");
		String contentType = r.getFile().getContentType();
		long size = r.getFile().getSize();
		if (size > 5 * 1024 * 1024L)
			throw new BusinessValidationException("Document file cannot exceed 5 MB.");
		if (!Set.of("application/pdf", "image/jpeg", "image/png").contains(contentType)) {
			throw new BusinessValidationException("Documents support only PDF, JPG/JPEG and PNG files.");
		}
	}

	private void validateRepeatableSections(EmployeeProfileRequest r) {
		if (r.getServiceHistory() != null)
			for (EmployeeServiceHistoryRequest x : r.getServiceHistory()) {
				if (isBlankService(x))
					continue;
				validateServiceHistory(x, r.getJoiningDate(), r.getRetirementDate());
			}
		if (r.getSalaryHistory() != null)
			for (EmployeeSalaryRequest x : r.getSalaryHistory()) {
				if (isBlankSalary(x))
					continue;
				validateSalaryHistory(x, r.getJoiningDate(), r.getRetirementDate());
			}
		if (r.getQualifications() != null)
			for (EmployeeQualificationRequest x : r.getQualifications()) {
				if (isBlankQualification(x))
					continue;
				validateQualification(x, r.getJoiningDate(), r.getRetirementDate(), r.getDateOfBirth());
			}
		if (r.getTrainingSkills() != null)
			for (EmployeeTrainingRequest x : r.getTrainingSkills()) {
				if (isBlankTraining(x))
					continue;
				validateTraining(x, r.getJoiningDate(), r.getRetirementDate(), r.getDateOfBirth());
			}
		if (r.getDocuments() != null)
			for (EmployeeDocumentRequest x : r.getDocuments())
				validateDocument(x);
	}

	private boolean isBlankService(EmployeeServiceHistoryRequest r) {
		return r == null || (r.getDesignationId() == null && r.getOfficeId() == null
				&& r.getLocationId() == null && r.getFromDate() == null && !StringUtils.hasText(r.getOrderNumber())
				&& !StringUtils.hasText(r.getRemarks()));
	}

	private boolean isBlankSalary(EmployeeSalaryRequest r) {
		return r == null || (r.getBasicPay() == null && r.getEffectiveFrom() == null && r.getGradePay() == null
				&& !StringUtils.hasText(r.getPayScale()) && !StringUtils.hasText(r.getPayLevel())
				&& !StringUtils.hasText(r.getRemarks()));
	}

	private boolean isBlankQualification(EmployeeQualificationRequest r) {
		return r == null || (!StringUtils.hasText(r.getQualificationName()) && r.getStartDate() == null
				&& r.getEndDate() == null && r.getPassingYear() == null);
	}

	private boolean isBlankTraining(EmployeeTrainingRequest r) {
		return r == null || (!StringUtils.hasText(r.getTrainingName()) && r.getFromDate() == null
				&& r.getToDate() == null && !StringUtils.hasText(r.getCertificateNumber()));
	}

	private void validateName(String value, String field, boolean required) {
		if (!StringUtils.hasText(value)) {
			if (required)
				throw new BusinessValidationException(field + " is required.");
			return;
		}
		String v = value.trim().replaceAll("\\s+", " ");
		if (!NAME_PATTERN.matcher(v).matches())
			throw new BusinessValidationException(
					field + " can contain only A-Z, a-z, spaces and dot (.) and must not exceed 30 characters.");
	}

	private void validateDistinctNames(EmployeeProfileRequest r) {
		String full = normalizeCompare(r.getFullName());
		String father = normalizeCompare(r.getFatherName());
		String mother = normalizeCompare(r.getMotherName());
		String spouse = normalizeCompare(r.getSpouseName());
		if (full.equals(father) || full.equals(mother))
			throw new BusinessValidationException("Father's Name and Mother's Name cannot be same as Full Name.");
		if (father.equals(mother))
			throw new BusinessValidationException("Father's Name cannot be same as Mother's Name.");
		if (!spouse.isBlank() && (spouse.equals(full) || spouse.equals(father) || spouse.equals(mother)))
			throw new BusinessValidationException(
					"Spouse Name cannot be same as Full Name, Father's Name or Mother's Name.");
	}

	private void validateEmail(String value, String field) {
		if (!StringUtils.hasText(value))
			return;
		String v = value.trim();
		if (v.length() > 30 || !EMAIL_PATTERN.matcher(v).matches())
			throw new BusinessValidationException(
					field + " must be a valid email address and cannot exceed 30 characters.");
	}

	private void validateMobile(String value, String field, boolean required) {
		if (!StringUtils.hasText(value)) {
			if (required)
				throw new BusinessValidationException(field + " is required.");
			return;
		}
		if (!MOBILE_PATTERN.matcher(value.trim()).matches())
			throw new BusinessValidationException(field + " must be a valid 10-digit Indian mobile number.");
	}

	private void validatePan(String pan, boolean required) {
		if (!StringUtils.hasText(pan)) {
			if (required)
				throw new BusinessValidationException("PAN is required.");
			return;
		}
		if (!PAN_PATTERN.matcher(pan).matches())
			throw new BusinessValidationException("PAN must follow the standard format ABCDE1234F.");
	}

	/**
	 * PRAN remains optional, but if supplied it must contain exactly 12 digits.
	 * GPF No. is a separate free-text field and is deliberately not validated here.
	 */
	private void validatePran(String pran) {
		if (!StringUtils.hasText(pran)) {
			return;
		}
		if (!PRAN_PATTERN.matcher(pran).matches()) {
			throw new BusinessValidationException("PRAN must contain exactly 12 digits.");
		}
	}

	private void validateJoiningAndRetirement(EmployeeProfileRequest r) {
		LocalDate retirement = calculateRetirementDate(r.getDateOfBirth());
		r.setRetirementDate(retirement);
		if (r.getJoiningDate() == null)
			throw new BusinessValidationException("Joining Date is required.");
		if (!r.getJoiningDate().isAfter(r.getDateOfBirth()))
			throw new BusinessValidationException("Joining Date must be after Date of Birth.");
		if (!r.getJoiningDate().isBefore(retirement))
			throw new BusinessValidationException("Joining Date must be before Retirement Date.");
	}

	private void validateStateAndDistrict(String state, String district) {
	    if (!StringUtils.hasText(state)) {
	        throw new BusinessValidationException("State is required.");
	    }

	    // Direct database existence check
	    boolean isValidState = stateRepository.existsByNameIgnoreCaseAndActiveTrue(state.trim());
	    if (!isValidState) {
	        throw new BusinessValidationException("Selected state is invalid or inactive: " + state);
	    }

	    if (StringUtils.hasText(district)) {
	        boolean isValidDistrict = districtRepository.existsByNameIgnoreCaseAndActiveTrue(district.trim());
	        if (!isValidDistrict) {
	            throw new BusinessValidationException("Selected district is invalid or inactive: " + district);
	        }
	    }
	}

	private void validatePinCode(String pin) {
		if (!StringUtils.hasText(pin) || !PIN_PATTERN.matcher(pin.trim()).matches())
			throw new BusinessValidationException("PIN Code must be a valid 6-digit Indian PIN code.");
	}

//	private void validateEmergencyContact(String value) {
//		if (!StringUtils.hasText(value))
//			return;
//		String digits = value.replaceAll("\\D", "");
//		if (!digits.isEmpty() && digits.length() != 10)
//			throw new BusinessValidationException("Emergency Contact mobile must contain 10 digits when supplied.");
//		if (value.length() > 100)
//			throw new BusinessValidationException("Emergency Contact cannot exceed 100 characters.");
//	}

	private void validateDateRange(String section, LocalDate from, LocalDate to) {
		if (from == null)
			throw new BusinessValidationException(section + " start date is required.");
		if (to != null && from.isAfter(to))
			throw new BusinessValidationException(section + " start date cannot be after end date.");
	}

	private void validateWithinEmployment(String section, LocalDate from, LocalDate to, LocalDate joining,
			LocalDate retirement) {
		if (joining != null && from.isBefore(joining))
			throw new BusinessValidationException(section + " start date cannot be before Joining Date.");
		if (retirement != null && to != null && to.isAfter(retirement))
			throw new BusinessValidationException(section + " end date cannot be after Retirement Date.");
	}

	private void validateStartAfterBirth(String field, LocalDate date, LocalDate dateOfBirth) {
		if (date != null && dateOfBirth != null && !date.isAfter(dateOfBirth)) {
			throw new BusinessValidationException(field + " must be after the employee's Date of Birth (" + dateOfBirth + ").");
		}
	}

	private void validateMax(String value, int max, String field) {
		if (value != null && value.length() > max)
			throw new BusinessValidationException(field + " cannot exceed " + max + " characters.");
	}

	private String normalizeRequired(String v, String field) {
		if (!StringUtils.hasText(v))
			throw new BusinessValidationException(field + " is required.");
		return v.trim().replaceAll("\\s+", " ");
	}

	private String normalizeUpper(String v) {
		return StringUtils.hasText(v) ? v.trim().toUpperCase(Locale.ROOT) : null;
	}

	private String normalizeDigits(String v) {
		return StringUtils.hasText(v) ? v.replaceAll("[ -]", "").trim() : null;
	}

	private String normalizeCompare(String v) {
		return StringUtils.hasText(v) ? v.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT) : "";
	}

//	private boolean isValidVerhoeff(String value) {
//		int[][] d = { { 0, 1, 2, 3, 4, 5, 6, 7, 8, 9 }, { 1, 2, 3, 4, 0, 6, 7, 8, 9, 5 },
//				{ 2, 3, 4, 0, 1, 7, 8, 9, 5, 6 }, { 3, 4, 0, 1, 2, 8, 9, 5, 6, 7 }, { 4, 0, 1, 2, 3, 9, 5, 6, 7, 8 },
//				{ 5, 9, 6, 8, 7, 0, 4, 3, 2, 1 }, { 6, 5, 7, 9, 8, 1, 0, 2, 3, 4 }, { 7, 8, 9, 5, 6, 2, 3, 0, 4, 1 },
//				{ 8, 6, 5, 7, 9, 3, 2, 4, 0, 1 }, { 9, 7, 8, 6, 5, 4, 1, 3, 2, 0 } };
//		int[][] p = { { 0, 1, 2, 3, 4, 5, 6, 7, 8, 9 }, { 1, 5, 7, 6, 2, 8, 3, 0, 9, 4 },
//				{ 5, 8, 0, 3, 7, 9, 6, 1, 4, 2 }, { 8, 9, 1, 6, 0, 4, 3, 5, 2, 7 }, { 9, 4, 5, 3, 1, 2, 6, 8, 7, 0 },
//				{ 4, 2, 8, 6, 5, 7, 3, 9, 0, 1 }, { 2, 7, 9, 3, 8, 0, 6, 4, 1, 5 }, { 7, 0, 4, 6, 9, 1, 3, 2, 5, 8 } };
//		int[] inv = { 0, 4, 3, 2, 1, 5, 6, 7, 8, 9 };
//		int c = 0;
//		for (int i = value.length() - 1; i >= 0; i--)
//			c = d[c][p[(value.length() - i) % 8][value.charAt(i) - '0']];
//		return c == 0;
//	}
}
