package com.gov.ems.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

@Component
@Slf4j
public class NotificationClient {

    private final RestClient restClient;
    private final boolean enabled;

    public NotificationClient(
            @Value("${ems.notification.enabled:true}") boolean enabled,
            @Value("${ems.notification.base-url:http://10.79.9.57:8091}") String baseUrl,
            @Value("${ems.notification.service-token:change-me}") String serviceToken) {
        this.enabled = enabled;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2000);
        requestFactory.setReadTimeout(2000);
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(baseUrl)
                .defaultHeader("X-Service-Token", serviceToken)
                .build();
    }

    public String sendOtp(String email, String mobile, String otp, String purpose) {
        if (!enabled) {
            log.warn("Notification server disabled; OTP delivery skipped for purpose={} target={}", purpose, mask(email, mobile));
            return "DISABLED";
        }
        try {
            NotificationRequest request = new NotificationRequest(email, mobile, otp, purpose);
            NotificationResponse response = restClient.post()
                    .uri("/api/notifications/otp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(NotificationResponse.class);
            return response != null && response.status() != null ? response.status() : "SENT";
        } catch (Exception ex) {
            log.error("Notification server request failed: {}", ex.getMessage());
            throw new IllegalStateException("Unable to send OTP notification. Please try again.");
        }
    }


    public void sendLoginNotification(String email, String mobile, String userName, String ipAddress) {
        if (!enabled) return;
        try {
            restClient.post().uri("/api/notifications/login").contentType(MediaType.APPLICATION_JSON)
                    .body(new LoginNotificationRequest(email, mobile, userName, ipAddress)).retrieve().toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Login notification could not be delivered: {}", ex.getMessage());
        }
    }

    public record NotificationRequest(String email, String mobile, String otp, String purpose) {}
    public record LoginNotificationRequest(String email, String mobile, String userName, String ipAddress) {}
    public record NotificationResponse(String status, String message) {}

    private String mask(String email, String mobile) {
        if (email != null && email.contains("@")) return email.substring(0, Math.min(2, email.indexOf('@'))) + "***@" + email.substring(email.indexOf('@') + 1);
        if (mobile != null && mobile.length() > 4) return "******" + mobile.substring(mobile.length() - 4);
        return "***";
    }
}
