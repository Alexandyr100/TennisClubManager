package com.tennisclub.tennis_club_manager.notification;

public interface BrevoApiClient {

    boolean sendEmail(String recipientEmail, String recipientName, String subject, String htmlContent);
}
