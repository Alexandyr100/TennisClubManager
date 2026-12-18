package com.tennisclub.tennis_club_manager.notification;

public interface BrevoApiClient {

    boolean isConfigured();

    boolean sendEmail(String recipientEmail, String recipientName, String subject, String htmlContent);
}
