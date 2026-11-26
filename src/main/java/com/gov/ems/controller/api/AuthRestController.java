package com.gov.ems.controller.api;

import com.gov.ems.dto.auth.*;
import com.gov.ems.dto.common.ApiResponse;
import com.gov.ems.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthRestController {
    private final AuthService authService;

    @SecurityRequirements
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<SignupResponse>> signup(@Valid @RequestBody SignupRequest request, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(ApiResponse.success("Signup request submitted successfully", authService.signup(request, httpRequest)));
    }

    @SecurityRequirements
    @PostMapping("/signup/verify-otp")
    public ResponseEntity<ApiResponse<Void>> verifySignupOtp(@RequestParam String email, @RequestParam String otp, HttpServletRequest request) {
        authService.verifySignupOtp(email, otp, request);
        return ResponseEntity.ok(ApiResponse.success("Signup OTP verified successfully"));
    }

    @SecurityRequirements
    @PostMapping("/signin/request-otp")
    public ResponseEntity<ApiResponse<Void>> requestSigninOtp(@RequestParam String identifier,
                                                               @RequestParam(defaultValue = "SMS") String channel,
                                                               HttpServletRequest request) {
        authService.requestLoginOtp(identifier, channel, request);
        return ResponseEntity.ok(ApiResponse.success("OTP sent successfully"));
    }

    @SecurityRequirements
    @PostMapping("/signin/verify-otp")
    public ResponseEntity<ApiResponse<AuthResponse>> verifySigninOtp(@RequestParam String identifier,
                                                                      @RequestParam String otp,
                                                                      HttpServletRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Authentication successful", authService.verifyLoginOtp(identifier, otp, request)));
    }

    @SecurityRequirements
    @PostMapping("/refresh-token")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", authService.refreshToken(request)));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@AuthenticationPrincipal UserDetails userDetails,
                                                             @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails != null) authService.logout(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully"));
    }
}
