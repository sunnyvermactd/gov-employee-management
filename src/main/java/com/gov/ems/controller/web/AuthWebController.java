package com.gov.ems.controller.web;

import com.gov.ems.dto.auth.AuthResponse;
import com.gov.ems.dto.auth.SigninRequest;
import com.gov.ems.dto.auth.SignupRequest;
import com.gov.ems.entity.Department;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.DepartmentRepository;
import com.gov.ems.service.AuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@Slf4j
@RequiredArgsConstructor
public class AuthWebController {

    private final AuthService authService;
    private final DepartmentRepository departmentRepository;

    @GetMapping("/")
    public String index() {
        return "redirect:/signin";
    }

    @GetMapping("/signup")
    public String showSignupPage(Model model) {
        if (!model.containsAttribute("signupRequest")) {
            model.addAttribute("signupRequest", new SignupRequest());
        }
        List<Department> departments = departmentRepository.findByActiveTrue();
        model.addAttribute("departments", departments);
        return "auth/signup";
    }

    @PostMapping("/signup")
    public String processSignup(@Valid @ModelAttribute("signupRequest") SignupRequest signupRequest,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("departments", departmentRepository.findByActiveTrue());
            return "auth/signup";
        }

        try {
            authService.signup(signupRequest);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Registration submitted successfully! Your account is now PENDING APPROVAL by Administrator.");
            return "redirect:/signin";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("departments", departmentRepository.findByActiveTrue());
            return "auth/signup";
        }
    }

    @GetMapping("/signin")
    public String showSigninPage(Model model,
                                 @RequestParam(value = "logout", required = false) String logout,
                                 @RequestParam(value = "error", required = false) String error) {
        if (!model.containsAttribute("signinRequest")) {
            model.addAttribute("signinRequest", new SigninRequest());
        }
        if (logout != null) {
            model.addAttribute("successMessage", "You have been logged out successfully.");
        }
        if (error != null) {
            model.addAttribute("errorMessage", "Invalid email or password.");
        }
        return "auth/signin";
    }

    @PostMapping("/signin")
    public String processSignin(@Valid @ModelAttribute("signinRequest") SigninRequest signinRequest,
                                BindingResult bindingResult,
                                Model model,
                                HttpServletResponse response,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/signin";
        }

        try {
            AuthResponse authResponse = authService.signin(signinRequest);
            
            // Set JWT token cookie
            Cookie jwtCookie = new Cookie("jwt_token", authResponse.getAccessToken());
            jwtCookie.setHttpOnly(true);
            jwtCookie.setPath("/");
            jwtCookie.setMaxAge((int) authResponse.getExpiresIn());
            response.addCookie(jwtCookie);

            redirectAttributes.addFlashAttribute("welcomeMessage", "Welcome back, " + authResponse.getUser().getFullName() + "!");
            return "redirect:/dashboard";
        } catch (Exception ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "auth/signin";
        }
    }

    @GetMapping("/logout")
    public String processLogout(HttpServletResponse response, RedirectAttributes redirectAttributes) {
        Cookie jwtCookie = new Cookie("jwt_token", null);
        jwtCookie.setHttpOnly(true);
        jwtCookie.setPath("/");
        jwtCookie.setMaxAge(0);
        response.addCookie(jwtCookie);

        redirectAttributes.addFlashAttribute("successMessage", "Logged out successfully.");
        return "redirect:/signin";
    }

    @GetMapping("/forgot-password")
    public String showForgotPasswordPage() {
        return "auth/forgot-password";
    }
}
