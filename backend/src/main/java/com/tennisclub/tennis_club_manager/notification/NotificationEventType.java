package com.tennisclub.tennis_club_manager.notification;

public final class NotificationEventType {

    public static final String GROUP_ENROLLED_MAIN = "GROUP_ENROLLED_MAIN";
    public static final String GROUP_ENROLLED_RESERVE = "GROUP_ENROLLED_RESERVE";
    public static final String GROUP_ENROLLMENT_CANCELLED = "GROUP_ENROLLMENT_CANCELLED";
    public static final String RESERVE_PROMOTED = "RESERVE_PROMOTED";
    public static final String TRAINING_UPDATED = "TRAINING_UPDATED";
    public static final String TRAINING_CANCELLED = "TRAINING_CANCELLED";
    public static final String INDIVIDUAL_BOOKED = "INDIVIDUAL_BOOKED";
    public static final String INDIVIDUAL_CANCELLED = "INDIVIDUAL_CANCELLED";
    public static final String INDIVIDUAL_SLOT_REMOVED = "INDIVIDUAL_SLOT_REMOVED";
    public static final String MATCH_ACCEPTED = "MATCH_ACCEPTED";
    public static final String MATCH_UPDATED = "MATCH_UPDATED";
    public static final String MATCH_RESULT_SUBMITTED = "MATCH_RESULT_SUBMITTED";
    public static final String MATCH_CONFIRMED = "MATCH_CONFIRMED";
    public static final String MATCH_CANCELLED = "MATCH_CANCELLED";

    private NotificationEventType() {
    }
}
