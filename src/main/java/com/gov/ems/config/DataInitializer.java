package com.gov.ems.config;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.gov.ems.auth.entity.AuthAccount;
import com.gov.ems.auth.repository.AuthAccountRepository;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Caste;
import com.gov.ems.entity.Designation;
import com.gov.ems.entity.District;
import com.gov.ems.entity.Location;
import com.gov.ems.entity.Role;
import com.gov.ems.entity.Skill;
import com.gov.ems.entity.State;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.CasteRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.DistrictRepository;
import com.gov.ems.repository.LocationRepository;
import com.gov.ems.repository.RoleRepository;
import com.gov.ems.repository.SkillRepository;
import com.gov.ems.repository.StateRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

	private final RoleRepository roleRepository;
	private final AppUserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final DesignationRepository designationRepository;
	private final CasteRepository casteRepository;
	private final SkillRepository skillRepository;
	private final LocationRepository locationRepository;
	private final StateRepository stateRepository;
	private final DistrictRepository districtRepository;
	private final AuthAccountRepository authAccountRepository;
	private final JdbcTemplate jdbcTemplate;

	@Override
	public void run(String... args) {

		log.info("========================================");
		log.info("Starting EMS Master Data Initialization");
		log.info("========================================");

		repairExistingSchemaData();
		normalizeLegacyDepartmentRole();
		initRoles();
		initDesignations();
		initCastes();
		initSkills();
		initLocations();
		initStates();
		initDistricts();
		initSuperAdmin();

		log.info("========================================");
		log.info("EMS Master Data Initialization Completed");
		log.info("========================================");
	}

	/**
	 * Repairs nullable values created by newly introduced columns on existing
	 * installations. Hibernate's ddl-auto=update cannot safely add a NOT NULL
	 * column to a table that already contains rows, so these columns are kept
	 * migration-safe and existing rows are backfilled here after schema update.
	 */
	private void repairExistingSchemaData() {
		try {
			if (tableExists("employee_profiles") && columnExists("employee_profiles", "pwbd")) {
				int updated = jdbcTemplate.update("UPDATE employee_profiles SET pwbd = FALSE WHERE pwbd IS NULL");
				if (updated > 0) log.info("Backfilled pwbd=false for {} existing employee profile(s).", updated);
			}

			if (tableExists("employee_transfer_details") && columnExists("employee_transfer_details", "account_type")) {
				int updated = jdbcTemplate.update(
						"UPDATE employee_transfer_details t "
						+ "SET account_type = COALESCE(NULLIF(t.from_account_type, ''), NULLIF(e.account_type, ''), 'UNKNOWN') "
						+ "FROM employee_profiles e WHERE t.employee_id = e.id AND t.account_type IS NULL");
				if (updated > 0) log.info("Backfilled account_type for {} existing transfer record(s).", updated);
			}
		} catch (Exception ex) {
			log.warn("Existing schema data repair skipped: {}", ex.getMessage());
		}
	}

	private boolean columnExists(String tableName, String columnName) {
		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='public' AND table_name=? AND column_name=?",
				Integer.class, tableName, columnName);
		return count != null && count > 0;
	}

	// =========================================================
	// ROLES
	// =========================================================

	/**
	 * Normalize only obsolete legacy values. DEPARTMENT_ADMIN is a valid current
	 * role and must never be converted to OFFICE_ADMIN_CREATER.
	 */
	private void normalizeLegacyDepartmentRole() {
		try {
			if (!tableExists("roles")) return;
			jdbcTemplate.execute("ALTER TABLE roles DROP CONSTRAINT IF EXISTS roles_role_code_check");
			if (tableExists("app_users")) {
				Integer superCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles WHERE role_code='SUPER_ADMIN'", Integer.class);
				Integer restrictedCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles WHERE role_code='RESTRICTED_SUPER_ADMIN'", Integer.class);
				if (restrictedCount != null && restrictedCount > 0) {
					if (superCount != null && superCount > 0) {
						jdbcTemplate.update("UPDATE app_users SET role_id=(SELECT id FROM roles WHERE role_code='SUPER_ADMIN') WHERE role_id IN (SELECT id FROM roles WHERE role_code='RESTRICTED_SUPER_ADMIN')");
						jdbcTemplate.update("DELETE FROM roles WHERE role_code='RESTRICTED_SUPER_ADMIN'");
					} else {
						jdbcTemplate.update("UPDATE roles SET role_code='SUPER_ADMIN', role_name='SUPER ADMIN' WHERE role_code='RESTRICTED_SUPER_ADMIN'");
					}
				}
			}
			if (tableExists("auth_accounts")) {
				jdbcTemplate.update("UPDATE auth_accounts SET role_code='DEPARTMENT_ADMIN' WHERE role_code IN ('OFFICE_ADMIN')");
				jdbcTemplate.update("UPDATE auth_accounts SET role_code='SUPER_ADMIN' WHERE role_code='RESTRICTED_SUPER_ADMIN'");
			}
			Integer constraintCount = jdbcTemplate.queryForObject(
					"SELECT COUNT(*) FROM pg_constraint WHERE conname='roles_role_code_check'", Integer.class);
			if (constraintCount == null || constraintCount == 0) {
				jdbcTemplate.execute("ALTER TABLE roles ADD CONSTRAINT roles_role_code_check CHECK (role_code IN ('DEPARTMENT_ADMIN','SUPER_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','EMPLOYEE'))");
			}
		} catch (Exception ex) { log.warn("Legacy role normalization skipped: {}", ex.getMessage()); }
	}

	private boolean tableExists(String tableName) {
		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='public' AND table_name=?",
				Integer.class, tableName);
		return count != null && count > 0;
	}

	private void initRoles() {

		for (RoleCode code : RoleCode.values()) {

			if (roleRepository.findByRoleCode(code).isEmpty()) {

				Role role = Role.builder().roleCode(code).roleName(code.name().replace("_", " ")).active(true).build();

				roleRepository.save(role);

				log.info("Initialized Role: {}", code);
			}
		}
	}

	// =========================================================
	// DESIGNATIONS
	// =========================================================

	private void initDesignations() {

		List<Designation> designations = List.of(

				Designation.builder().code("DES001").name("Commissioner of Taxes").displayOrder(1).build(),

				Designation.builder().code("DES002").name("Addl. Commissioner of Taxes").displayOrder(2).build(),

				Designation.builder().code("DES003").name("Special Commissioner of Taxes").displayOrder(3).build(),

				Designation.builder().code("DES004").name("Special Officer").displayOrder(4).build(),

				Designation.builder().code("DES005").name("Joint Commissioner of Taxes").displayOrder(5).build(),

				Designation.builder().code("DES006").name("Deputy Commissioner of Taxes").displayOrder(6).build(),

				Designation.builder().code("DES007").name("Assistant Commissioner of Taxes").displayOrder(7).build(),

				Designation.builder().code("DES008").name("Superintendent of Taxes").displayOrder(8).build(),

				Designation.builder().code("DES009").name("Inspector of Taxes").displayOrder(9).build(),

				Designation.builder().code("DES010").name("Registrar").displayOrder(10).build(),

				Designation.builder().code("DES011").name("Office Superintendent").displayOrder(11).build(),

				Designation.builder().code("DES012").name("Senior Assistant").displayOrder(12).build(),

				Designation.builder().code("DES013").name("Junior Assistant").displayOrder(13).build(),

				Designation.builder().code("DES014").name("Peon").displayOrder(14).build(),

				Designation.builder().code("DES015").name("Driver").displayOrder(15).build(),

				Designation.builder().code("DES016").name("Chowkidar").displayOrder(16).build(),

				Designation.builder().code("DES017").name("Information Technology Officer").displayOrder(17).build(),

				Designation.builder().code("DES018").name("Multi Tasking Staff").displayOrder(18).build());

		for (Designation designation : designations) {

			if (designationRepository.findByCode(designation.getCode()).isEmpty()) {

				designationRepository.save(designation);
			}
		}
	}

	// =========================================================
	// CASTES
	// =========================================================

	private void initCastes() {

		List<Caste> castes = List.of(

				Caste.builder().code("GEN").name("General").displayOrder(1).build(),

				Caste.builder().code("SC").name("SC").displayOrder(2).build(),

				Caste.builder().code("ST").name("ST").displayOrder(3).build(),

				Caste.builder().code("OBC").name("OBC").displayOrder(4).build(),

				Caste.builder().code("EWS").name("EWS").displayOrder(5).build(),

				Caste.builder().code("OTH").name("Other").displayOrder(6).build());

		for (Caste caste : castes) {

			if (casteRepository.findByCode(caste.getCode()).isEmpty()) {

				casteRepository.save(caste);
			}
		}
	}

	// =========================================================
	// SKILLS
	// =========================================================

	private void initSkills() {

		List<Skill> skills = List.of(

				Skill.builder().code("JAVA").name("Java").displayOrder(1).build(),

				Skill.builder().code("ACCOUNTING").name("Accounting").displayOrder(2).build(),

				Skill.builder().code("COMPUTER").name("Computer Skills").displayOrder(3).build(),

				Skill.builder().code("OTHERS").name("Others").displayOrder(99).build());

		for (Skill skill : skills) {

			if (skillRepository.findByCode(skill.getCode()).isEmpty()) {

				skillRepository.save(skill);
			}
		}
	}

	// =========================================================
	// OFFICES
	// =========================================================

	// =========================================================
	// LOCATIONS
	// =========================================================

	/**
	 * IMPORTANT:
	 *
	 * Locations are initialized ONLY here.
	 *
	 * Do NOT initialize locations again inside initOffices(),
	 * initRequiredLocations() or any other method.
	 */
	private void initLocations() {

		List<Location> locations = List.of(

				location("LOC-01", "DHUBRI"), location("LOC-02", "HAILAKANDI"), location("LOC-03", "HAFLONG"),
				location("LOC-04", "JORHAT"), location("LOC-05", "NORTH LAKHIMPUR"), location("LOC-06", "BARPETA"),
				location("LOC-07", "DIBRUGARH"), location("LOC-08", "TINSUKIA"), location("LOC-09", "GUWAHATI C"),
				location("LOC-10", "GOALPARA"), location("LOC-11", "NAGAON"), location("LOC-12", "TANGLA"),
				location("LOC-13", "GUWAHATI D"), location("LOC-14", "TEZPUR"), location("LOC-15", "KOKRAJHAR"),
				location("LOC-16", "KARIMGANJ"), location("LOC-17", "NAHARKATIA"), location("LOC-18", "MORIGAON"),
				location("LOC-19", "GUWAHATI A"), location("LOC-20", "SIVSAGAR"), location("LOC-21", "SILCHAR"),
				location("LOC-22", "DHEMAJI"), location("LOC-23", "BARPETA ROAD"), location("LOC-24", "GUWAHATI"),
				location("LOC-25", "DHEKIAJULI"), location("LOC-26", "GUWAHATI B"), location("LOC-27", "DOOM DOOMA"),
				location("LOC-28", "BONGAIGAON"), location("LOC-29", "DIGBOI"), location("LOC-30", "GOLAGHAT"),
				location("LOC-31", "HOJAI"), location("LOC-32", "NALBARI"), location("LOC-33", "DIPHU"),
				location("LOC-34", "MANGALDOI"), location("LOC-35", "BISWANATH CHARIALI"));

		for (Location location : locations) {

			if (locationRepository.findByLocationCode(location.getLocationCode()).isEmpty()) {

				locationRepository.save(location);

				log.info("Initialized Location: code={}, name={}", location.getLocationCode(),
						location.getLocationName());
			}
		}

		log.info("Initialized unique Locations: {}", locations.size());
	}

	private Location location(String code, String name) {

		return Location.builder().locationCode(code).locationName(name).locationType("City").active(true).build();
	}

	// =========================================================
	// STATES
	// =========================================================

	private void initStates() {

		List<State> states = List.of(

				state("ST-AP", "Andhra Pradesh"), state("ST-AR", "Arunachal Pradesh"), state("ST-AS", "Assam"),
				state("ST-BR", "Bihar"), state("ST-CG", "Chhattisgarh"), state("ST-GA", "Goa"),
				state("ST-GJ", "Gujarat"), state("ST-HR", "Haryana"), state("ST-HP", "Himachal Pradesh"),
				state("ST-JH", "Jharkhand"), state("ST-KA", "Karnataka"), state("ST-KL", "Kerala"),
				state("ST-MP", "Madhya Pradesh"), state("ST-MH", "Maharashtra"), state("ST-MN", "Manipur"),
				state("ST-ML", "Meghalaya"), state("ST-MZ", "Mizoram"), state("ST-NL", "Nagaland"),
				state("ST-OR", "Odisha"), state("ST-PB", "Punjab"), state("ST-RJ", "Rajasthan"),
				state("ST-SK", "Sikkim"), state("ST-TN", "Tamil Nadu"), state("ST-TS", "Telangana"),
				state("ST-TR", "Tripura"), state("ST-UP", "Uttar Pradesh"), state("ST-UK", "Uttarakhand"),
				state("ST-WB", "West Bengal"), state("ST-DL", "Delhi"), state("ST-JK", "Jammu and Kashmir"),
				state("ST-LA", "Ladakh"), state("ST-PY", "Puducherry"), state("ST-CH", "Chandigarh"),
				state("ST-AN", "Andaman and Nicobar Islands"),
				state("ST-DN", "Dadra and Nagar Haveli and Daman and Diu"), state("ST-LD", "Lakshadweep"));

		for (State state : states) {

			if (stateRepository.findByCode(state.getCode()).isEmpty()) {

				stateRepository.save(state);
			}
		}

		log.info("Initialized States: {}", states.size());
	}

	private State state(String code, String name) {

		return State.builder().code(code).name(name).active(true).build();
	}

	// =========================================================
	// DISTRICTS
	// =========================================================

	private void initDistricts() {

		List<District> districts = List.of(

				district("DST-01", "BAJALI"), district("DST-02", "BAKSA"), district("DST-03", "BARPETA"),
				district("DST-04", "BISWANATH"), district("DST-05", "BONGAIGAON"), district("DST-06", "CACHAR"),
				district("DST-07", "CHARAIDEO"), district("DST-08", "CHIRANG"), district("DST-09", "DARRANG"),
				district("DST-10", "DHEMAJI"), district("DST-11", "DHUBRI"), district("DST-12", "DIBRUGARH"),
				district("DST-13", "DIMA HASAO"), district("DST-14", "GOALPARA"), district("DST-15", "GOLAGHAT"),
				district("DST-16", "HAILAKANDI"), district("DST-17", "HOJAI"), district("DST-18", "JORHAT"),
				district("DST-19", "KAMRUP"), district("DST-20", "KAMRUP METROPOLITAN"),
				district("DST-21", "KARBI ANGLONG"), district("DST-22", "KOKRAJHAR"), district("DST-23", "LAKHIMPUR"),
				district("DST-24", "MAJULI"), district("DST-25", "MORIGAON"), district("DST-26", "NAGAON"),
				district("DST-27", "NALBARI"), district("DST-28", "SIVASAGAR"), district("DST-29", "SONITPUR"),
				district("DST-30", "SOUTH SALMARA-MANKACHAR"), district("DST-31", "SRIBHUMI"),
				district("DST-32", "TAMULPUR"), district("DST-33", "TINSUKIA"), district("DST-34", "UDALGURI"),
				district("DST-35", "WEST KARBI ANGLONG"));

		for (District district : districts) {

			if (districtRepository.findByCode(district.getCode()).isEmpty()) {

				districtRepository.save(district);
			}
		}

		log.info("Initialized Districts: {}", districts.size());
	}

	private District district(String code, String name) {

		return District.builder().code(code).name(name).active(true).build();
	}

	// =========================================================
	// SUPER ADMIN
	// =========================================================

	private void initSuperAdmin() {

		String adminEmail = "admin@ems.gov.in";

		Role superAdminRole = roleRepository.findByRoleCode(RoleCode.SUPER_ADMIN)
				.orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role was not initialized"));
		AppUser superAdmin = userRepository.findByEmail(adminEmail)
				.orElseGet(() -> userRepository.save(AppUser.builder().fullName("System Administrator")
						.email(adminEmail).mobileNo("9999999999").password(passwordEncoder.encode("Admin@123"))
						.employeeCode("EMP-ADMIN-001").role(superAdminRole).enabled(true).accountLocked(false)
						.failedLoginAttempts(0).build()));
		superAdmin.setRole(superAdminRole);
		superAdmin.setEnabled(true);
		userRepository.save(superAdmin);

		// There is exactly one Super Admin: admin@ems.gov.in.
		Role departmentAdminRole = roleRepository.findByRoleCode(RoleCode.DEPARTMENT_ADMIN)
				.orElseThrow(() -> new IllegalStateException("DEPARTMENT_ADMIN role was not initialized"));
		userRepository.findAll().stream()
				.filter(u -> !adminEmail.equalsIgnoreCase(u.getEmail()) && u.getRole() != null
						&& u.getRole().getRoleCode() == RoleCode.SUPER_ADMIN)
				.forEach(u -> { u.setRole(departmentAdminRole); userRepository.save(u); });

		if (authAccountRepository.findByEmployeeUserId(superAdmin.getId()).isEmpty()) {
			authAccountRepository.save(AuthAccount.builder().employeeUserId(superAdmin.getId())
					.fullName(superAdmin.getFullName()).email(superAdmin.getEmail()).mobileNo(superAdmin.getMobileNo())
					.passwordHash(superAdmin.getPassword()).roleCode(RoleCode.SUPER_ADMIN).enabled(true)
					.signupOtpVerified(true).accountLocked(false).failedLoginAttempts(0).build());
		}
		authAccountRepository.findAll().stream()
				.filter(a -> !adminEmail.equalsIgnoreCase(a.getEmail()) && a.getRoleCode() == RoleCode.SUPER_ADMIN)
				.forEach(a -> { a.setRoleCode(RoleCode.DEPARTMENT_ADMIN); authAccountRepository.save(a); });
		log.info("Initialized Super Admin User: {}", adminEmail);
	}
}