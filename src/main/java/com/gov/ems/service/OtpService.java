package com.gov.ems.service;

import com.gov.ems.auth.entity.AuthAccount;
import com.gov.ems.auth.entity.OtpChallenge;
import com.gov.ems.auth.entity.OtpStatus;
import com.gov.ems.auth.repository.OtpChallengeRepository;
import com.gov.ems.auth.repository.AuthAccountRepository;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.notification.NotificationClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@Slf4j
@RequiredArgsConstructor
public class OtpService {
    private final OtpChallengeRepository otpRepository;
    private final AuthAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationClient notificationClient;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${ems.otp.expiry-minutes:5}") private long expiryMinutes;
    @Value("${ems.otp.max-attempts:5}") private int maxAttempts;
    @Value("${ems.otp.resend-limit:3}") private int resendLimit;

    public OtpChallenge send(AuthAccount account, String purpose, String ipAddress, String channel) {
        OtpChallenge previous = otpRepository.findTopByAccountIdAndPurposeOrderByGeneratedAtDesc(account.getId(), purpose).orElse(null);
        int resendCount = previous == null ? 0 : previous.getResendCount();
        if (resendCount >= resendLimit) throw new BusinessValidationException("OTP resend limit reached. Please try again later.");

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        OtpChallenge challenge = OtpChallenge.builder()
                .accountId(account.getId()).purpose(purpose).target(channel.equalsIgnoreCase("SMS") ? account.getMobileNo() : account.getEmail())
                .channel(channel.toUpperCase()).codeHash(passwordEncoder.encode(otp)).expiresAt(LocalDateTime.now().plusMinutes(expiryMinutes))
                .status(OtpStatus.GENERATED).maxAttempts(maxAttempts).resendCount(resendCount + 1).ipAddress(ipAddress).deliveryStatus("PENDING").build();
        challenge = otpRepository.save(challenge);

        String delivery = notificationClient.sendOtp(account.getEmail(), account.getMobileNo(), otp, purpose);
        challenge.setStatus(OtpStatus.SENT);
        challenge.setDeliveryStatus(delivery);
        return otpRepository.save(challenge);
    }

    public void verify(AuthAccount account, String purpose, String otp) {
        OtpChallenge challenge = otpRepository.findTopByAccountIdAndPurposeOrderByGeneratedAtDesc(account.getId(), purpose)
                .orElseThrow(() -> new BusinessValidationException("No OTP was requested."));
        LocalDateTime now = LocalDateTime.now();
        if (challenge.getExpiresAt().isBefore(now)) {
            challenge.setStatus(OtpStatus.EXPIRED); otpRepository.save(challenge);
            throw new BusinessValidationException("OTP has expired. Please request a new OTP.");
        }
        if (challenge.getStatus() == OtpStatus.VERIFIED || challenge.getStatus() == OtpStatus.BLOCKED) {
            throw new BusinessValidationException("OTP is no longer valid.");
        }
        if (challenge.getVerificationAttempts() >= challenge.getMaxAttempts()) {
            challenge.setStatus(OtpStatus.BLOCKED); otpRepository.save(challenge);
            throw new BusinessValidationException("Maximum OTP verification attempts exceeded.");
        }
        challenge.setVerificationAttempts(challenge.getVerificationAttempts() + 1);
        if (!passwordEncoder.matches(otp, challenge.getCodeHash())) {
            challenge.setStatus(challenge.getVerificationAttempts() >= challenge.getMaxAttempts() ? OtpStatus.BLOCKED : OtpStatus.FAILED);
            otpRepository.save(challenge);
            throw new BusinessValidationException("Invalid OTP.");
        }
        challenge.setStatus(OtpStatus.VERIFIED);
        challenge.setVerifiedAt(now);
        otpRepository.save(challenge);
    }
}
