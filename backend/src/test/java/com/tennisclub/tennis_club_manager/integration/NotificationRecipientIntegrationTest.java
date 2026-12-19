package com.tennisclub.tennis_club_manager.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort;
import com.tennisclub.tennis_club_manager.notification.NotificationRecipientPort.RecipientInfo;

class NotificationRecipientIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private NotificationRecipientPort recipientPort;

    @Test
    void findsRecipientTogetherWithTheirClubName() {
        UUID clubId = insertClub("ТК Хасково");
        UUID userId = insertUser(clubId, "player", "recipient");

        Optional<RecipientInfo> recipient = recipientPort.findRecipient(userId, clubId);

        assertTrue(recipient.isPresent());
        assertEquals(userId, recipient.get().id());
        assertEquals("First Last", recipient.get().fullName());
        assertEquals("ТК Хасково", recipient.get().clubName());
    }

    @Test
    void doesNotFindRecipientThroughAnotherClub() {
        UUID ownClub = insertClub("ТК Хасково");
        UUID otherClub = insertClub("ТК Ямбол");
        UUID userId = insertUser(ownClub, "player", "recipient");

        assertTrue(recipientPort.findRecipient(userId, otherClub).isEmpty());
    }
}
