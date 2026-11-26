package com.gov.ems.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@Slf4j
@RequiredArgsConstructor
public class SecurityConfig {

	private final UserDetailsServiceImpl userDetailsService;
	private final JwtAuthenticationFilter jwtAuthenticationFilter;

	// ============================================================
	// PASSWORD ENCODER
	// ============================================================

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	// ============================================================
	// AUTHENTICATION PROVIDER
	// ============================================================

	@Bean
	public DaoAuthenticationProvider authenticationProvider() {

		DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();

		authProvider.setUserDetailsService(userDetailsService);
		authProvider.setPasswordEncoder(passwordEncoder());

		return authProvider;
	}

	// ============================================================
	// AUTHENTICATION MANAGER
	// ============================================================

	@Bean
	public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {

		return authConfig.getAuthenticationManager();
	}

	// ============================================================
	// AUTHENTICATION ENTRY POINT
	// ============================================================

	@Bean
	public AuthenticationEntryPoint authenticationEntryPoint() {

		return (request, response, authException) -> {

			Authentication authentication = org.springframework.security.core.context.SecurityContextHolder.getContext()
					.getAuthentication();

			log.error(
					"SECURITY_AUTHENTICATION_REQUIRED " + "method={} uri={} query={} remote={} session={} "
							+ "principal={} auth={} message={}",

					request.getMethod(), request.getRequestURI(), request.getQueryString(), request.getRemoteAddr(),
					request.getSession(false) != null,

					authentication != null ? authentication.getName() : "ANONYMOUS",

					authentication != null ? authentication.getAuthorities() : "[]",

					authException != null ? authException.getMessage() : "none");

			// Browser pages should return to sign-in instead of showing a Whitelabel 401.
			String accept = request.getHeader("Accept");
			if (accept != null && accept.contains("text/html") && !request.getRequestURI().startsWith("/api/")) {
				response.sendRedirect(
						request.getContextPath() + "/signin?error=Session+expired.+Please+sign+in+again.");
				return;
			}
			response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Authentication is required for this resource");
		};
	}

	// ============================================================
	// ACCESS DENIED HANDLER
	// ============================================================

	@Bean
	public AccessDeniedHandler accessDeniedHandler() {

		return (request, response, accessDeniedException) -> {

			Authentication authentication = org.springframework.security.core.context.SecurityContextHolder.getContext()
					.getAuthentication();

			log.error(
					"SECURITY_ACCESS_DENIED " + "method={} uri={} query={} remote={} session={} "
							+ "principal={} auth={} message={}",

					request.getMethod(), request.getRequestURI(), request.getQueryString(), request.getRemoteAddr(),
					request.getSession(false) != null,

					authentication != null ? authentication.getName() : "ANONYMOUS",

					authentication != null ? authentication.getAuthorities() : "[]",

					accessDeniedException != null ? accessDeniedException.getMessage() : "none");

			// 403 = authenticated but not authorized
			response.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied");
		};
	}

	// ============================================================
	// SECURITY FILTER CHAIN
	// ============================================================

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

		http

				// ----------------------------------------------------
				// CSRF
				// ----------------------------------------------------

				.csrf(AbstractHttpConfigurer::disable)

				// ----------------------------------------------------
				// CORS
				// ----------------------------------------------------

				.cors(Customizer.withDefaults())

				// ----------------------------------------------------
				// HEADERS
				// ----------------------------------------------------

				.headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))

				// ----------------------------------------------------
				// SESSION
				// ----------------------------------------------------

				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))

				// ----------------------------------------------------
				// AUTHORIZATION
				// ----------------------------------------------------

				.authorizeHttpRequests(auth -> auth

						// =================================================
						// PUBLIC WEB UI & API
						// =================================================

						.requestMatchers("/", "/signup", "/signup/verify-otp", "/signin", "/forgot-password", "/logout",

								// Authentication APIs
								"/api/auth/**",

								// Public signup APIs
								"/api/public/signup-masters/**",
								// Health Check APIs
								"/actuator/health", "/actuator/health/**",

								// Static resources
								"/public/homepage-documents/**", "/public/homepage-logos/**", "/favicon.ico", "/css/**", "/js/**", "/images/**", "/fonts/**", "/webjars/**",

								// Development / documentation
								"/error", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
						.permitAll()

						// LEAVE MANAGEMENT: prohibit Super Admin and all other roles
						.requestMatchers("/leaves/master/**", "/api/leaves/master/**").hasRole("OFFICE_ADMIN_CREATER")
						.requestMatchers("/leaves/approvals/**", "/api/leaves/pending", "/api/leaves/*/decision").hasRole("OFFICE_ADMIN_APPROVER")
						.requestMatchers("/leaves/**", "/api/leaves/types", "/api/employees/*/leaves", "/api/employees/*/leave-balances")
						.hasAnyRole("EMPLOYEE", "OFFICE_ADMIN_CREATER", "OFFICE_ADMIN_APPROVER")

						// TRANSFER
						.requestMatchers("/transfers/**")
						.hasAnyRole("OFFICE_ADMIN_CREATER", "OFFICE_ADMIN_APPROVER", "DEPARTMENT_ADMIN", "SUPER_ADMIN")

						// =================================================
						// SUPER ADMIN
						// =================================================

						.requestMatchers("/api/admin/**", "/admin/**").hasRole("SUPER_ADMIN")

						// =================================================
						// OFFICE ADMIN APPROVER
						// =================================================

						.requestMatchers("/api/employee-approvals/**")
						.hasAnyRole("OFFICE_ADMIN_APPROVER", "SUPER_ADMIN")

						.requestMatchers("/OFFICE_ADMIN_APPROVER/**").hasAnyRole("OFFICE_ADMIN_APPROVER", "SUPER_ADMIN")

						// =================================================
						// EMPLOYEE PROFILE - READ / EXPORT / ATTACHMENTS
						// =================================================

						.requestMatchers("/employees/*/profile/export/**", "/employees/*/profile/photo",
								"/employees/*/profile/documents/*/file",
								"/employees/*/profile/service-history/*/order-copy")
						.hasAnyRole("EMPLOYEE", "DEPARTMENT_ADMIN", "OFFICE_ADMIN_CREATER", "OFFICE_ADMIN_APPROVER",
								"SUPER_ADMIN")

						// =================================================
						// EMPLOYEE PROFILE - GET
						// =================================================

						.requestMatchers(HttpMethod.GET, "/employees/*/profile/**")
						.hasAnyRole("DEPARTMENT_ADMIN", "OFFICE_ADMIN_CREATER", "OFFICE_ADMIN_APPROVER", "SUPER_ADMIN")

						// =================================================
						// CREATE EMPLOYEE PAGE
						// =================================================

						.requestMatchers(HttpMethod.GET, "/employees/new").hasRole("OFFICE_ADMIN_CREATER")

						// =================================================
						// EDIT EMPLOYEE PAGE
						// =================================================

						.requestMatchers(HttpMethod.GET, "/employees/*/edit").hasRole("OFFICE_ADMIN_CREATER")

						// =================================================
						// EMPLOYEE / DASHBOARD PAGES
						// =================================================

						.requestMatchers(HttpMethod.GET, "/employees/**", "/dashboard")
						.hasAnyRole("EMPLOYEE", "DEPARTMENT_ADMIN", "OFFICE_ADMIN_CREATER", "OFFICE_ADMIN_APPROVER",
								"SUPER_ADMIN")

						// =================================================
						// MONTHLY SALARY
						// =================================================

						.requestMatchers(HttpMethod.POST, "/employees/*/profile/monthly-salary")
						.hasAnyRole("DEPARTMENT_ADMIN", "OFFICE_ADMIN_CREATER", "SUPER_ADMIN")

						// =================================================
						// EMPLOYEE CREATE
						// =================================================

						.requestMatchers(HttpMethod.POST, "/employees/new").hasRole("OFFICE_ADMIN_CREATER")

						.requestMatchers(HttpMethod.POST, "/employees/**")
						.hasAnyRole("OFFICE_ADMIN_CREATER", "SUPER_ADMIN")

						// =================================================
						// EMPLOYEE UPDATE
						// =================================================

						.requestMatchers(HttpMethod.PUT, "/employees/**")
						.hasAnyRole("OFFICE_ADMIN_CREATER", "SUPER_ADMIN")

						// =================================================
						// EMPLOYEE PATCH
						// =================================================

						.requestMatchers(HttpMethod.PATCH, "/employees/**")
						.hasAnyRole("OFFICE_ADMIN_CREATER", "SUPER_ADMIN")

						// =================================================
						// EMPLOYEE DELETE
						// =================================================

						.requestMatchers(HttpMethod.DELETE, "/employees/**")
						.hasAnyRole("OFFICE_ADMIN_CREATER", "SUPER_ADMIN")

						// =================================================
						// EMPLOYEE API - GET
						// =================================================

						.requestMatchers(HttpMethod.GET, "/api/employees/**")
						.hasAnyRole("EMPLOYEE", "DEPARTMENT_ADMIN", "OFFICE_ADMIN_CREATER", "OFFICE_ADMIN_APPROVER",
								"SUPER_ADMIN")

						// =================================================
						// EMPLOYEE API - WRITE
						// =================================================

						.requestMatchers("/api/employees/**").hasAnyRole("OFFICE_ADMIN_CREATER", "SUPER_ADMIN")

						// =================================================
						// EVERYTHING ELSE
						// =================================================

						.anyRequest().authenticated())

				// ----------------------------------------------------
				// AUTHENTICATION PROVIDER
				// ----------------------------------------------------

				.authenticationProvider(authenticationProvider())

				// ----------------------------------------------------
				// JWT FILTER
				// ----------------------------------------------------

				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)

				// ----------------------------------------------------
				// EXCEPTION HANDLING
				// ----------------------------------------------------

				.exceptionHandling(ex -> ex.authenticationEntryPoint(authenticationEntryPoint())
						.accessDeniedHandler(accessDeniedHandler()))

				// ----------------------------------------------------
				// LOGOUT
				// ----------------------------------------------------

				.logout(logout -> logout

						.logoutUrl("/logout")

						.logoutSuccessUrl("/")

						.invalidateHttpSession(true)

						.clearAuthentication(true)

						.deleteCookies("JSESSIONID", "jwt_token")

						.permitAll());

		return http.build();
	}
}