package com.tennisclub.tennis_club_manager.notification;

import java.util.Optional;
import java.util.UUID;

public interface NotificationRecipientPort {

    record RecipientInfo(UUID id, String email, String fullName, String clubName) {
    }

    Optional<RecipientInfo> findRecipient(UUID userId, UUID clubId);
}
