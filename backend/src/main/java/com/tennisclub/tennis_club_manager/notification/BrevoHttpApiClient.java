package com.tennisclub.tennis_club_manager.notification;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class BrevoHttpApiClient implements BrevoApiClient {

    private static final Logger log = LoggerFactory.getLogger(BrevoHttpApiClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiUrl;
    private final String apiKey;
    private final String senderName;
    private final String senderEmail;
    private final Duration timeout;

    public BrevoHttpApiClient(
            ObjectMapper objectMapper,
            @Value("${brevo.api-url:https://api.brevo.com/v3/smtp/email}") String apiUrl,
            @Value("${brevo.api-key:${BREVO_API_KEY:}}") String apiKey,
            @Value("${brevo.sender-name:${BREVO_SENDER_NAME:Tennis Club Platform}}") String senderName,
            @Value("${brevo.sender-email:${BREVO_SENDER_EMAIL:no-reply@tennisclub.local}}") String senderEmail,
            @Value("${brevo.timeout-seconds:10}") long timeoutSeconds
    ) {
        this.objectMapper = objectMapper;
        this.apiUrl = apiUrl;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.senderName = senderName;
        this.senderEmail = senderEmail;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public boolean sendEmail(String recipientEmail, String recipientName, String subject, String htmlContent) {
        if (apiKey.isEmpty()) {
            log.warn("BREVO_API_KEY is not configured; keeping email notification pending for retry");
            return false;
        }
        if (recipientEmail == null || recipientEmail.isBlank()) {
            log.warn("Recipient email is blank; cannot dispatch notification");
            return false;
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sender", Map.of("name", senderName, "email", senderEmail));

        Map<String, Object> toEntry = new LinkedHashMap<>();
        toEntry.put("email", recipientEmail);
        if (recipientName != null && !recipientName.isBlank()) {
            toEntry.put("name", recipientName);
        }
        body.put("to", List.of(toEntry));
        body.put("subject", subject);
        body.put("htmlContent", htmlContent);

        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder(URI.create(apiUrl))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(timeout)
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            if (statusCode == 201 || (statusCode >= 200 && statusCode < 300)) {
                return true;
            }
            log.warn("Brevo API returned HTTP {} while sending email", statusCode);
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Brevo API request was interrupted", ex);
            return false;
        } catch (IOException | RuntimeException ex) {
            log.warn("Brevo API request failed: {}", ex.getMessage());
            return false;
        }
    }
}
