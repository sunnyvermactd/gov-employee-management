package com.gov.ems.controller.web;

import java.util.stream.Collectors;
import java.time.Instant;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.gov.ems.dto.auth.AuthResponse;
import com.gov.ems.dto.auth.SigninRequest;
import com.gov.ems.dto.auth.SignupRequest;
import com.gov.ems.service.AuthService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@Slf4j
@RequiredArgsConstructor
public class AuthWebController {
	private final AuthService authService;
	private final com.gov.ems.repository.HomepageResourceRepository homepageResourceRepository;
    private final com.gov.ems.repository.EmployeeProfileRepository employeeProfileRepository;
    private final com.gov.ems.master.repository.OfficeMasterRepository officeMasterRepository;
    private final com.gov.ems.repository.EmployeeTransferRepository employeeTransferRepository;
    private final com.gov.ems.repository.EmployeeLeaveRepository employeeLeaveRepository;

	@GetMapping("/")
	public String index(Model model) {
        var publishedResources = homepageResourceRepository.findByActiveTrueOrderByDisplayOrderAscIdDesc();
        model.addAttribute("homepageResources", publishedResources);
        model.addAttribute("homepageHasNotices", publishedResources.stream().anyMatch(r -> "NOTICE".equals(r.getCategory())));
        model.addAttribute("employeeCount", employeeProfileRepository.count());
        model.addAttribute("officeCount", officeMasterRepository.count());
        model.addAttribute("transferCount", employeeTransferRepository.count());
        model.addAttribute("leaveCount", employeeLeaveRepository.count());
		return "landing";
	}

	@GetMapping({ "/signup", "/register" })
	public String showSignupPage(Model model, HttpSession session,
			@RequestParam(value="startAgain", required=false) boolean startAgain,
			@RequestParam(value="verified", required=false) boolean verified) {
		if (startAgain) { session.removeAttribute("signupOtpEmail"); session.removeAttribute("signupRequestSnapshot"); session.removeAttribute("signupOtpChannel"); }
		if (!model.containsAttribute("signupRequest"))
			model.addAttribute("signupRequest", new SignupRequest());
		model.addAttribute("otpSent", session.getAttribute("signupOtpEmail") != null);
		if (verified) {
			model.addAttribute("successMessage", "Your OTP is successfully verified. Signup completed successfully and is pending administrator approval.");
		}
		return "auth/signup-page";
	}

	@PostMapping("/signup")
	public String processSignup(@Valid @ModelAttribute("signupRequest") SignupRequest request,
			BindingResult bindingResult, Model model, HttpSession session, HttpServletRequest httpRequest) {
		if (bindingResult.hasErrors()) {
			model.addAttribute("otpSent", false);
			model.addAttribute("fieldErrors", bindingResult.getFieldErrors().stream().collect(Collectors
					.toMap(error -> error.getField(), error -> error.getDefaultMessage(), (first, second) -> first)));
			return "auth/signup-page";
		}
		try {
			authService.signup(request, httpRequest);
			session.setAttribute("signupOtpEmail", request.getEmail());
			session.setAttribute("signupOtpChannel", request.getOtpChannel());
			session.setAttribute("signupRequestSnapshot", request);
			model.addAttribute("signupRequest", request);
			model.addAttribute("otpSent", true);
			model.addAttribute("successMessage",
					"Signup OTP sent via your selected channel. Enter the OTP to complete signup verification.");
			return "auth/signup-page";
		} catch (Exception ex) {
			session.removeAttribute("signupOtpEmail");
			session.removeAttribute("signupRequestSnapshot");
			session.removeAttribute("signupOtpChannel");
			model.addAttribute("otpSent", false);
			model.addAttribute("errorMessage", ex.getMessage());
			return "auth/signup-page";
		}
	}

	@PostMapping("/signup/resend-otp")
	public String resendSignupOtp(HttpSession session, HttpServletRequest request, RedirectAttributes ra) {
		String email = (String) session.getAttribute("signupOtpEmail");
		if (email == null) { ra.addFlashAttribute("errorMessage", "Signup session expired. Please start again."); return "redirect:/signup"; }
		try {
			// Re-submit the OTP using the existing account.
			com.gov.ems.auth.entity.AuthAccount account = authService.findAuthAccountForSignup(email);
			authService.resendSignupOtp(account, (String) session.getAttribute("signupOtpChannel"), request);
			ra.addFlashAttribute("successMessage", "A new signup OTP has been sent.");
		} catch (Exception ex) { ra.addFlashAttribute("errorMessage", ex.getMessage()); }
		return "redirect:/signup";
	}

	@PostMapping("/signup/verify-otp")
	public String verifySignupOtp(@RequestParam String otp, HttpSession session, HttpServletRequest request,
			RedirectAttributes ra) {
		String email = (String) session.getAttribute("signupOtpEmail");
		log.info("SIGNUP_OTP_VERIFY_START method={} uri={} remote={} sessionPresent={} email={} otpLength={} authenticated={}",
				request.getMethod(), request.getRequestURI(), request.getRemoteAddr(),
				session != null, email, otp != null ? otp.length() : 0,
				org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication() != null);
		if (email == null) {
			ra.addFlashAttribute("errorMessage", "Signup OTP session expired. Please register again.");
			return "redirect:/signup";
		}
		try {
			authService.verifySignupOtp(email, otp, request);
			log.info("SIGNUP_OTP_VERIFY_SUCCESS email={} sessionId={}", email, session.getId());
			session.removeAttribute("signupOtpEmail");
			session.removeAttribute("signupRequestSnapshot");
			session.removeAttribute("signupOtpChannel");
			return "redirect:/signup?verified=true";
		} catch (Exception ex) {
			log.error("SIGNUP_OTP_VERIFY_FAILED email={} sessionId={} exceptionType={} message={}",
					email, session.getId(), ex.getClass().getName(), ex.getMessage(), ex);
			ra.addFlashAttribute("errorMessage", ex.getMessage());
			return "redirect:/signup";
		}
	}

	@GetMapping("/signin")
	public String showSigninPage(Model model, @RequestParam(value = "logout", required = false) String logout,
			@RequestParam(value = "error", required = false) String error) {
		if (!model.containsAttribute("signinRequest")) {
			model.addAttribute("signinRequest", new SigninRequest());
		}
		if (logout != null) {
			model.addAttribute("successMessage", "You have been logged out successfully.");
		}
		if (error != null) {
			model.addAttribute("errorMessage", error);
		}
		return "auth/signin";
	}

	@PostMapping("/signin")
	public String processSignin(@Valid @ModelAttribute("signinRequest") SigninRequest signinRequest,
			BindingResult bindingResult, Model model, HttpServletRequest request, HttpServletResponse response,
			RedirectAttributes ra) {
		if (bindingResult.hasErrors()) {
			return "auth/signin";
		}
		try {
			AuthResponse authResponse = authService.signin(signinRequest.getUsername(), signinRequest.getPassword(),
					request);

			Cookie jwtCookie = new Cookie("jwt_token", authResponse.getAccessToken());
			jwtCookie.setHttpOnly(true);
			jwtCookie.setPath("/");
			jwtCookie.setMaxAge((int) authResponse.getExpiresIn());
			response.addCookie(jwtCookie);
			Instant loginAt = Instant.now();
			HttpSession webSession = request.getSession(true);
			long loginAtMs = loginAt.toEpochMilli();
			long logoutAtMs = loginAt.plusMillis(authResponse.getExpiresIn() * 1000L).toEpochMilli();
			webSession.setAttribute("emsLoginAt", loginAtMs);
			webSession.setAttribute("emsLogoutAt", logoutAtMs);
			log.info("WEB_LOGIN_SESSION_INITIALIZED user={} role={} loginAt={} logoutAt={} sessionId={} tokenExpiresInSeconds={}",
					authResponse.getUser().getEmail(), authResponse.getUser().getRole(),
					loginAtMs, logoutAtMs, webSession.getId(), authResponse.getExpiresIn());

			ra.addFlashAttribute("welcomeMessage", "Welcome back, " + authResponse.getUser().getFullName() + "!");
			return "redirect:/dashboard";
		} catch (Exception ex) {
			model.addAttribute("errorMessage", ex.getMessage());
			return "auth/signin";
		}
	}

	@GetMapping("/logout")
	public String processLogout(HttpServletRequest request, HttpServletResponse response, RedirectAttributes ra) {
		Cookie jwtCookie = new Cookie("jwt_token", null);
		jwtCookie.setHttpOnly(true);
		jwtCookie.setPath("/");
		jwtCookie.setMaxAge(0);
		response.addCookie(jwtCookie);
		HttpSession session = request.getSession(false);
		if (session != null) session.invalidate();
		ra.addFlashAttribute("successMessage", "Logged out successfully.");
		return "redirect:/";
	}

	@GetMapping("/forgot-password")
	public String showForgotPasswordPage() {
		return "auth/forgot-password";
	}
}
