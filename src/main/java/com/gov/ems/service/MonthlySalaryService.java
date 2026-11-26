package com.gov.ems.service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.salary.MonthlySalaryRequest;
import com.gov.ems.dto.salary.MonthlySalaryResponse;
import com.gov.ems.dto.salary.SalaryUploadResult;
import com.gov.ems.entity.EmployeeMonthlySalary;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.EmployeeMonthlySalaryRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.security.UserPrincipal;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MonthlySalaryService {
	private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
	private static final DateTimeFormatter MONTH_NAME = new DateTimeFormatterBuilder().parseCaseInsensitive()
			.appendPattern("MMMM-yyyy").toFormatter(Locale.ENGLISH);
	private static final DateTimeFormatter MONTH_SHORT = new DateTimeFormatterBuilder().parseCaseInsensitive()
			.appendPattern("MMM-yyyy").toFormatter(Locale.ENGLISH);

	private final EmployeeMonthlySalaryRepository monthlyRepository;
	private final EmployeeProfileRepository employeeRepository;

	@Transactional
	public MonthlySalaryResponse save(Long employeeId, MonthlySalaryRequest request, UserPrincipal user) {
		ensureWriteRole(user);
		EmployeeProfile employee = authorizedEmployee(employeeId, user);
		LocalDate period = normalizePeriod(request.getSalaryPeriod());
		EmployeeMonthlySalary entity = request.getRecordId() == null
				? monthlyRepository.findByEmployeeIdAndSalaryPeriod(employeeId, period)
						.orElseGet(EmployeeMonthlySalary::new)
				: monthlyRepository.findById(request.getRecordId())
						.orElseThrow(() -> new ResourceNotFoundException("Monthly salary record not found."));

		if (entity.getId() != null && !entity.getEmployee().getId().equals(employeeId))
			throw new UnauthorizedAccessException("Salary record does not belong to this employee.");
		entity.setEmployee(employee);
		entity.setSalaryPeriod(period);
		applyAndCalculate(entity, request);
		return toResponse(monthlyRepository.save(entity));
	}

	@Transactional(readOnly = true)
	public List<MonthlySalaryResponse> employeeHistory(Long employeeId, UserPrincipal user) {
		authorizedEmployee(employeeId, user);
		return monthlyRepository.findAll((root, query, cb) -> cb.equal(root.get("employee").get("id"), employeeId),
				Sort.by(Sort.Direction.DESC, "salaryPeriod")).stream().map(this::toResponse).toList();
	}

	@Transactional(readOnly = true)
	public Page<MonthlySalaryResponse> search(UserPrincipal user, String employeeCode, String employeeName,
			LocalDate periodFrom, LocalDate periodTo, String officeType, String officeName, Pageable pageable) {

		Specification<EmployeeMonthlySalary> spec = (root, query, cb) -> {

			Join<EmployeeMonthlySalary, EmployeeProfile> employee = root.join("employee");

			List<Predicate> predicates = new ArrayList<>();

			if (StringUtils.hasText(employeeCode)) {
				predicates.add(
						cb.like(cb.lower(employee.get("employeeCode")), "%" + employeeCode.trim().toLowerCase() + "%"));
			}

			if (StringUtils.hasText(employeeName)) {
				predicates.add(
						cb.like(cb.lower(employee.get("fullName")), "%" + employeeName.trim().toLowerCase() + "%"));
			}

			if (periodFrom != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("salaryPeriod"), normalizePeriod(periodFrom)));
			}

			if (periodTo != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("salaryPeriod"), normalizePeriod(periodTo)));
			}

			if (StringUtils.hasText(officeType)) {
				predicates.add(cb.equal(cb.lower(employee.get("officeType")), officeType.trim().toLowerCase()));
			}

			if (StringUtils.hasText(officeName)) {
				predicates.add(cb.equal(cb.lower(employee.get("officeName")), officeName.trim().toLowerCase()));
			}

			addUserScope(user, employee, cb, predicates);

			return cb.and(predicates.toArray(new Predicate[0]));
		};

		return monthlyRepository.findAll(spec, pageable).map(this::toResponse);
	}

	@Transactional(readOnly = true)
	public List<MonthlySalaryResponse> searchForExport(UserPrincipal user, String employeeCode, String employeeName,
			LocalDate periodFrom, LocalDate periodTo, String officeType, String officeName) {
		return search(user, employeeCode, employeeName, periodFrom, periodTo, officeType, officeName,
				PageRequest.of(0, 100000, Sort.by(Sort.Direction.ASC, "salaryPeriod"))).getContent();
	}

	@Transactional
	public SalaryUploadResult upload(MultipartFile file, UserPrincipal user) {
		return upload(file, user, null);
	}

	@Transactional
	public SalaryUploadResult uploadForEmployee(MultipartFile file, Long employeeId, UserPrincipal user) {
		ensureWriteRole(user);
		authorizedEmployee(employeeId, user);
		return upload(file, user, employeeId);
	}

	private SalaryUploadResult upload(MultipartFile file, UserPrincipal user, Long targetEmployeeId) {
		ensureWriteRole(user);
		if (file == null || file.isEmpty())
			throw new BusinessValidationException("Please select an Excel file.");
		String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
		if (!name.endsWith(".xlsx") && !name.endsWith(".xls"))
			throw new BusinessValidationException("Only .xlsx or .xls Excel files are allowed.");

		SalaryUploadResult result = SalaryUploadResult.builder().build();
		try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
			boolean salarySheetFound = false;
			for (Sheet sheet : workbook) {
				if ("SALARY".equalsIgnoreCase(sheet.getSheetName().trim()) || workbook.getNumberOfSheets() == 1) {
					salarySheetFound = true;
					parseSalarySheet(sheet, user, result, targetEmployeeId);
				}
			}
			if (!salarySheetFound)
				result.getErrors().add(
						"No SALARY sheet was found. The ARREAR sheet is intentionally not imported by the monthly salary uploader.");
		} catch (Exception ex) {
			throw new BusinessValidationException("Unable to read the Excel file: " + ex.getMessage());
		}
		return result;
	}

	private void parseSalarySheet(Sheet sheet, UserPrincipal user, SalaryUploadResult result, Long targetEmployeeId) {
		int headerRowNum = -1;
		Map<String, Integer> headers = new HashMap<>();
		for (int i = sheet.getFirstRowNum(); i <= Math.min(sheet.getLastRowNum(), 30); i++) {
			Row row = sheet.getRow(i);
			if (row == null)
				continue;
			Map<String, Integer> candidate = headerMap(row);
			if (candidate.containsKey("period")) {
				headerRowNum = i;
				headers = candidate;
				break;
			}
		}
		if (headerRowNum < 0) {
			result.getErrors().add("Sheet '" + sheet.getSheetName() + "': PERIOD header not found.");
			return;
		}

		String sheetEmployeeName = findEmployeeNameBeforeHeader(sheet, headerRowNum);
		String sheetEmployeeCode = findLabeledValueBeforeHeader(sheet, headerRowNum, "employee code", "employee id",
				"emp code");

		for (int r = headerRowNum + 1; r <= sheet.getLastRowNum(); r++) {
			Row row = sheet.getRow(r);
			if (row == null || rowIsBlank(row))
				continue;
			try {
				String code = text(row, headers.get("employee code"));
				if (!StringUtils.hasText(code))
					code = sheetEmployeeCode;
				String name = text(row, headers.get("employee name"));
				if (!StringUtils.hasText(name))
					name = sheetEmployeeName;
				EmployeeProfile employee = resolveEmployee(code, name);
				if (targetEmployeeId != null && (employee == null || !targetEmployeeId.equals(employee.getId())))
					throw new BusinessValidationException("The uploaded salary statement does not belong to the selected employee.");
				if (employee == null)
					throw new BusinessValidationException("Employee not found for row " + (r + 1)
							+ ". Employee Code/Name=" + (StringUtils.hasText(code) ? code : name));
				authorizeEmployee(employee, user);

				String periodText = text(row, headers.get("period"));
				if (!StringUtils.hasText(periodText) || "total".equalsIgnoreCase(periodText.trim()))
					continue;
				LocalDate period = parsePeriod(periodText,
						row.getCell(headers.get("period"), Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
				if (period == null)
					throw new BusinessValidationException("Invalid salary period at row " + (r + 1));

				// The supplied Annual Statement contains an ARREAR section below the
				// monthly salary rows. ARREAR rows do not contain PAY/BASIC PAY and
				// therefore must not create a normal monthly-salary record.
				if (!StringUtils.hasText(text(row, headers.get("pay")))
						&& !StringUtils.hasText(text(row, headers.get("basic pay"))))
					continue;

				MonthlySalaryRequest request = MonthlySalaryRequest.builder().salaryPeriod(period)
						.pay(decimal(row, headers, "pay")).gradePay(decimal(row, headers, "grade pay"))
						.basicPay(decimal(row, headers, "basic pay"))
						.dearnessAllowance(decimal(row, headers, "dearness allowance"))
						.houseRent(decimal(row, headers, "house rent"))
						.medicalAllowance(decimal(row, headers, "medical allowance"))
						.others(decimal(row, headers, "others"))
						.gpfSubscription(decimal(row, headers, "gpf subscription")).gis(decimal(row, headers, "gis"))
						.ptax(decimal(row, headers, "ptax")).build();
				EmployeeMonthlySalary existing = monthlyRepository
						.findByEmployeeIdAndSalaryPeriod(employee.getId(), period).orElse(null);
				if (existing != null)
					request.setRecordId(existing.getId());
				save(employee.getId(), request, user);
				if (existing == null)
					result.setInserted(result.getInserted() + 1);
				else
					result.setUpdated(result.getUpdated() + 1);
			} catch (Exception ex) {
				result.setSkipped(result.getSkipped() + 1);
				result.getErrors().add("Row " + (r + 1) + ": " + ex.getMessage());
			}
		}
	}

	private Map<String, Integer> headerMap(Row row) {
		Map<String, Integer> map = new HashMap<>();
		for (Cell c : row) {
			String h = normalize(text(c));
			if (h.isBlank())
				continue;
			if (h.contains("period"))
				map.put("period", c.getColumnIndex());
			else if (h.equals("pay"))
				map.put("pay", c.getColumnIndex());
			else if (h.equals("grade pay"))
				map.put("grade pay", c.getColumnIndex());
			else if (h.equals("basic pay"))
				map.put("basic pay", c.getColumnIndex());
			else if (h.contains("dearness") || h.equals("da"))
				map.put("dearness allowance", c.getColumnIndex());
			else if (h.contains("house rent") || h.equals("hra"))
				map.put("house rent", c.getColumnIndex());
			else if (h.contains("medical"))
				map.put("medical allowance", c.getColumnIndex());
			else if (h.equals("others") || h.equals("other"))
				map.put("others", c.getColumnIndex());
			else if (h.equals("gross pay") || h.equals("gross"))
				map.put("gross pay", c.getColumnIndex());
			else if (h.contains("gpf subscription") || h.equals("gpf"))
				map.put("gpf subscription", c.getColumnIndex());
			else if (h.equals("gis"))
				map.put("gis", c.getColumnIndex());
			else if (h.equals("ptax") || h.equals("p tax"))
				map.put("ptax", c.getColumnIndex());
			else if (h.contains("employee code") || h.equals("emp code") || h.equals("employee id"))
				map.put("employee code", c.getColumnIndex());
			else if (h.contains("employee name") || h.equals("name"))
				map.put("employee name", c.getColumnIndex());
		}
		return map;
	}

	private String findEmployeeNameBeforeHeader(Sheet sheet, int headerRow) {
		for (int r = 0; r < headerRow; r++) {
			Row row = sheet.getRow(r);
			if (row == null)
				continue;
			for (Cell cell : row) {
				String s = text(cell);
				if (StringUtils.hasText(s) && s.trim().length() >= 3 && !normalize(s).equals("salary")
						&& !normalize(s).contains("gross pay") && !normalize(s).contains("deductions")) {
					if (!s.matches(".*\\d{4}.*") && !s.toLowerCase(Locale.ROOT).contains("generated on"))
						return s.trim();
				}
			}
		}
		return null;
	}

	private String findLabeledValueBeforeHeader(Sheet sheet, int headerRow, String... labels) {
		for (int r = 0; r < headerRow; r++) {
			Row row = sheet.getRow(r);
			if (row == null)
				continue;
			for (int c = 0; c < row.getLastCellNum(); c++) {
				String label = normalize(text(row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL)));
				for (String wanted : labels)
					if (label.equals(normalize(wanted)) && c + 1 < row.getLastCellNum())
						return text(row.getCell(c + 1));
			}
		}
		return null;
	}

	private EmployeeProfile resolveEmployee(String code, String name) {
		if (StringUtils.hasText(code))
			return employeeRepository.findByEmployeeCode(code.trim()).orElse(null);
		if (!StringUtils.hasText(name))
			return null;
		List<EmployeeProfile> matches = employeeRepository.findByFullNameIgnoreCase(name.trim());
		if (matches.isEmpty())
			matches = employeeRepository.findByNormalizedFullName(name.trim());
		if (matches.size() == 1)
			return matches.get(0);
		if (matches.size() > 1)
			throw new BusinessValidationException(
					"Multiple employees have the name '" + name + "'. Use Employee Code in the Excel.");
		return null;
	}

	private void applyAndCalculate(EmployeeMonthlySalary e, MonthlySalaryRequest r) {
		BigDecimal pay = n(r.getPay()), grade = n(r.getGradePay());
		BigDecimal basic = r.getBasicPay();
		if (r.getPay() != null || r.getGradePay() != null)
			basic = pay.add(grade);
		basic = n(basic);
		e.setPay(pay);
		e.setGradePay(grade);
		e.setBasicPay(basic);
		e.setDearnessAllowance(n(r.getDearnessAllowance()));
		e.setHouseRent(n(r.getHouseRent()));
		e.setMedicalAllowance(n(r.getMedicalAllowance()));
		e.setOthers(n(r.getOthers()));
		e.setGrossPay(basic.add(e.getDearnessAllowance()).add(e.getHouseRent()).add(e.getMedicalAllowance())
				.add(e.getOthers()).setScale(2, RoundingMode.HALF_UP));
		e.setGpfSubscription(n(r.getGpfSubscription()));
		e.setGis(n(r.getGis()));
		e.setPtax(n(r.getPtax()));
		e.setTotalDeduction(e.getGpfSubscription().add(e.getGis()).add(e.getPtax()).setScale(2, RoundingMode.HALF_UP));
		e.setNetAmount(e.getGrossPay().subtract(e.getTotalDeduction()).setScale(2, RoundingMode.HALF_UP));
		e.setRemarks(r.getRemarks());
	}

	private void addUserScope(UserPrincipal user, jakarta.persistence.criteria.From<?, EmployeeProfile> employee,
			jakarta.persistence.criteria.CriteriaBuilder cb, List<jakarta.persistence.criteria.Predicate> predicates) {
		if (user == null)
			throw new UnauthorizedAccessException("Authentication is required.");
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return;
		if (StringUtils.hasText(user.getOfficeType()) && StringUtils.hasText(user.getOfficeName())) {
			predicates.add(cb.equal(cb.lower(employee.get("officeType")), user.getOfficeType().trim().toLowerCase()));
			predicates.add(cb.equal(cb.lower(employee.get("officeName")), user.getOfficeName().trim().toLowerCase()));
		}
	}

	private EmployeeProfile authorizedEmployee(Long employeeId, UserPrincipal user) {
		EmployeeProfile employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found."));
		authorizeEmployee(employee, user);
		return employee;
	}

	private void authorizeEmployee(EmployeeProfile employee, UserPrincipal user) {
		if (user == null)
			throw new UnauthorizedAccessException("Authentication is required.");
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return;
		if (StringUtils.hasText(user.getOfficeType()) && StringUtils.hasText(user.getOfficeName())) {
			if (!Objects.equals(normalize(employee.getOfficeType()), normalize(user.getOfficeType()))
					|| !Objects.equals(normalize(employee.getOfficeName()), normalize(user.getOfficeName())))
				throw new UnauthorizedAccessException("You do not have permission to access this employee's salary.");
		} else if (RoleCode.EMPLOYEE.name().equals(user.getRoleCode())) {
			String own = user.getEmployeeCode();
			if (!StringUtils.hasText(own) || !own.equalsIgnoreCase(employee.getEmployeeCode()))
				throw new UnauthorizedAccessException("You may access only your own salary.");
		}
	}

	private void ensureWriteRole(UserPrincipal user) {
		if (user == null || !(RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode())
				|| RoleCode.DEPARTMENT_ADMIN.name().equals(user.getRoleCode())
				|| RoleCode.OFFICE_ADMIN_CREATER.name().equals(user.getRoleCode())))
			throw new UnauthorizedAccessException(
					"Only Super Admin, Department Admin or OFFICE_ADMIN_CREATER can manage monthly salary.");
	}

	private LocalDate normalizePeriod(LocalDate d) {
		return d == null ? null : d.withDayOfMonth(1);
	}

	private LocalDate parsePeriod(String value, Cell cell) {
		if (cell != null && cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell))
			return cell.getLocalDateTimeCellValue().toLocalDate().withDayOfMonth(1);
		if (!StringUtils.hasText(value))
			return null;
		String v = value.trim().replace('/', '-');
		for (DateTimeFormatter f : List.of(MONTH_NAME, MONTH_SHORT, DateTimeFormatter.ofPattern("MM-yyyy"),
				DateTimeFormatter.ofPattern("M-yyyy"))) {
			try {
				return YearMonth.parse(v, f).atDay(1);
			} catch (DateTimeParseException ignored) {
			}
		}
		try {
			return LocalDate.parse(v).withDayOfMonth(1);
		} catch (DateTimeParseException ignored) {
			return null;
		}
	}

	private BigDecimal decimal(Row row, Map<String, Integer> headers, String key) {
		Integer c = headers.get(key);
		return c == null ? null : decimal(row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
	}

	private BigDecimal decimal(Cell c) {
		String s = text(c);
		if (!StringUtils.hasText(s))
			return null;
		try {
			return new BigDecimal(s.replace(",", "").trim());
		} catch (NumberFormatException e) {
			throw new BusinessValidationException("Invalid number: " + s);
		}
	}

	private String text(Row row, Integer c) {
		return c == null ? null : text(row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
	}

	private String text(Cell cell) {
		if (cell == null)
			return null;
		DataFormatter formatter = new DataFormatter(Locale.ENGLISH);
		return formatter.formatCellValue(cell).trim();
	}

	private boolean rowIsBlank(Row row) {
		for (Cell c : row)
			if (StringUtils.hasText(text(c)))
				return false;
		return true;
	}

	private String normalize(String s) {
		return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
	}

	private BigDecimal n(BigDecimal x) {
		return x == null ? ZERO : x.setScale(2, RoundingMode.HALF_UP);
	}

	private MonthlySalaryResponse toResponse(EmployeeMonthlySalary x) {
		EmployeeProfile e = x.getEmployee();
		return MonthlySalaryResponse.builder().id(x.getId()).employeeId(e.getId()).employeeCode(e.getEmployeeCode())
				.employeeName(e.getFullName()).officeType(e.getOfficeType()).officeName(e.getOfficeName())
				.salaryPeriod(x.getSalaryPeriod()).pay(x.getPay()).gradePay(x.getGradePay()).basicPay(x.getBasicPay())
				.dearnessAllowance(x.getDearnessAllowance()).houseRent(x.getHouseRent())
				.medicalAllowance(x.getMedicalAllowance()).others(x.getOthers()).grossPay(x.getGrossPay())
				.gpfSubscription(x.getGpfSubscription()).gis(x.getGis()).ptax(x.getPtax())
				.totalDeduction(x.getTotalDeduction()).netAmount(x.getNetAmount()).remarks(x.getRemarks()).build();
	}
}
