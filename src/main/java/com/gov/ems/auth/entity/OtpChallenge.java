package com.gov.ems.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "otp_challenges", indexes = {
        @Index(name = "idx_otp_account", columnList = "account_id"),
        @Index(name = "idx_otp_expires", columnList = "expires_at")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OtpChallenge {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "purpose", nullable = false, length = 30)
    private String purpose;

    @Column(name = "target", nullable = false, length = 160)
    private String target;

    @Column(name = "channel", nullable = false, length = 20)
    private String channel;

    @Column(name = "code_hash", nullable = false, length = 255)
    private String codeHash;

    @CreationTimestamp
    @Column(name = "generated_at", updatable = false)
    private LocalDateTime generatedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private OtpStatus status = OtpStatus.GENERATED;

    @Column(nullable = false)
    @Builder.Default
    private int verificationAttempts = 0;

    @Column(nullable = false)
    @Builder.Default
    private int maxAttempts = 5;

    @Column(nullable = false)
    @Builder.Default
    private int resendCount = 0;

    @Column(name = "ip_address", length = 100)
    private String ipAddress;

    @Column(name = "delivery_status", length = 30)
    private String deliveryStatus;
}
