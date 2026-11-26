package com.gov.ems.security;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.UserApprovalRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final AppUserRepository userRepository;
    private final UserApprovalRepository userApprovalRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = parseJwt(request);
            if (jwt != null && jwtUtils.validateJwtToken(jwt)) {
                String username = jwtUtils.getUsernameFromJwtToken(jwt);
                Long userId = jwtUtils.getUserIdFromJwtToken(jwt);
                // A JWT captures the state at login. A rejected/deleted account must
                // be disabled immediately, even if the browser still has that JWT.
                var currentUser = userId == null ? null : userRepository.findById(userId).orElse(null);
                boolean activeApproval = currentUser != null && userApprovalRepository
                        .findByUserId(userId)
                        .map(a -> a.getStatus() == ApprovalStatus.APPROVED)
                        .orElse(true); // Legacy / bootstrap accounts may have no approval row.
                if (currentUser != null && currentUser.isEnabled() && !currentUser.isAccountLocked()
                        && currentUser.getEmail().equalsIgnoreCase(username) && activeApproval) {
                    UserPrincipal userDetails = new UserPrincipal(currentUser);
                    var webSession = request.getSession(true);
                    long loginAt = jwtUtils.getIssuedAtEpochMs(jwt);
                    long logoutAt = jwtUtils.getExpirationEpochMs(jwt);
                    webSession.setAttribute("emsLoginAt", loginAt);
                    webSession.setAttribute("emsLogoutAt", logoutAt);
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities());

                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: {}", e.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");

        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7);
        }

        // Check for Cookie authentication (used by Thymeleaf frontend)
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("jwt_token".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        return null;
    }
}
