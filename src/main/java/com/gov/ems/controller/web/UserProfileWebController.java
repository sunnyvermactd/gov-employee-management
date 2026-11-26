package com.gov.ems.controller.web;

import com.gov.ems.dto.auth.ChangePasswordRequest;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.security.JwtUtils;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import com.gov.ems.service.AuthService;
import com.gov.ems.repository.AppUserRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Slf4j
@RequestMapping("/profile")
@RequiredArgsConstructor
public class UserProfileWebController {
    private final AuthService authService;
    private final AppUserRepository userRepository;
    private final JwtUtils jwtUtils;

    @GetMapping
    public String profile(@AuthenticationPrincipal UserPrincipal user, HttpSession session,
                          HttpServletRequest request, Model model) {
        if (user == null) return "redirect:/signin";

        // The JWT cookie is the source of truth for the authenticated web session.
        // Populate the HTTP session from the token when the session attributes are
        // missing (for example after a server restart or session recreation).
        Long loginAt = toLong(session.getAttribute("emsLoginAt"));
        Long logoutAt = toLong(session.getAttribute("emsLogoutAt"));
        if ((loginAt == null || logoutAt == null) && request.getCookies() != null) {
            String jwt = findJwtCookie(request.getCookies());
            if (jwt != null && jwtUtils.validateJwtToken(jwt)) {
                try {
                    loginAt = jwtUtils.getIssuedAtEpochMs(jwt);
                    logoutAt = jwtUtils.getExpirationEpochMs(jwt);
                    session.setAttribute("emsLoginAt", loginAt);
                    session.setAttribute("emsLogoutAt", logoutAt);
                } catch (Exception ignored) {
                    // Authentication has already been established by Spring Security.
                    // Leave the values unavailable only if the token cannot be read.
                }
            }
        }

        model.addAttribute("user", user);
        model.addAttribute("accountUser", userRepository.findById(user.getId()).orElse(null));
        model.addAttribute("changePasswordRequest", new ChangePasswordRequest());
        model.addAttribute("loginAt", loginAt);
        model.addAttribute("logoutAt", logoutAt);

        log.info("PROFILE_SESSION_INFO user={} role={} loginAt={} logoutAt={} sessionId={} jwtPresent={}",
                user.getEmail(), user.getRoleCode(), loginAt, logoutAt, session.getId(),
                findJwtCookie(request.getCookies()) != null);

        return "profile/profile";
    }

    @GetMapping("/session-info")
    @ResponseBody
    public java.util.Map<String, Long> sessionInfo(@AuthenticationPrincipal UserPrincipal user,
                                                    HttpSession session,
                                                    HttpServletRequest request) {
        if (user == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required");
        }

        Long loginAt = toLong(session.getAttribute("emsLoginAt"));
        Long logoutAt = toLong(session.getAttribute("emsLogoutAt"));

        if ((loginAt == null || logoutAt == null) && request.getCookies() != null) {
            String jwt = findJwtCookie(request.getCookies());
            if (jwt != null && jwtUtils.validateJwtToken(jwt)) {
                try {
                    loginAt = jwtUtils.getIssuedAtEpochMs(jwt);
                    logoutAt = jwtUtils.getExpirationEpochMs(jwt);
                    session.setAttribute("emsLoginAt", loginAt);
                    session.setAttribute("emsLogoutAt", logoutAt);
                } catch (Exception ex) {
                    log.warn("PROFILE_SESSION_INFO_JWT_PARSE_FAILED user={} message={}", user.getEmail(), ex.getMessage());
                }
            }
        }

        log.info("PROFILE_SESSION_API user={} role={} loginAt={} logoutAt={} sessionId={}",
                user.getEmail(), user.getRoleCode(), loginAt, logoutAt, session.getId());

        java.util.Map<String, Long> result = new java.util.HashMap<>();
        result.put("loginAt", loginAt);
        result.put("logoutAt", logoutAt);
        return result;
    }

    private static Long toLong(Object value) {
        if (value instanceof Number n) return n.longValue();
        if (value == null) return null;
        try { return Long.parseLong(value.toString()); } catch (NumberFormatException ex) { return null; }
    }

    private static String findJwtCookie(Cookie[] cookies) {
        for (Cookie cookie : cookies) {
            if ("jwt_token".equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    @PostMapping("/change-password")
    public String changePassword(@AuthenticationPrincipal UserPrincipal user,
                                 @Valid @ModelAttribute("changePasswordRequest") ChangePasswordRequest form,
                                 BindingResult bindingResult, RedirectAttributes ra) {
        if (user == null) return "redirect:/signin";
        if (bindingResult.hasErrors()) {
            ra.addFlashAttribute("errorMessage", bindingResult.getAllErrors().get(0).getDefaultMessage());
            return "redirect:/profile";
        }
        try {
            authService.changePassword(user.getEmail(), form);
            ra.addFlashAttribute("successMessage", "Your password is successfully changed.");
            return "redirect:/profile";
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/profile";
        }
    }
}
