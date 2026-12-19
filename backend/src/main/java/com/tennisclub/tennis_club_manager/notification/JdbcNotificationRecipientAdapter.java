package com.tennisclub.tennis_club_manager.notification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class JdbcNotificationRecipientAdapter implements NotificationRecipientPort {

    private static final String QUERY = """
            SELECT u.id, u.email, u.first_name, u.last_name, c.name AS club_name
            FROM users u
            JOIN clubs c ON c.id = u.club_id
            WHERE u.id = ? AND u.club_id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcNotificationRecipientAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<RecipientInfo> findRecipient(UUID userId, UUID clubId) {
        List<RecipientInfo> results = jdbcTemplate.query(
                QUERY,
                (rs, rowNum) -> {
                    UUID id = rs.getObject("id", UUID.class);
                    String email = rs.getString("email");
                    String firstName = rs.getString("first_name");
                    String lastName = rs.getString("last_name");
                    String fullName = ((firstName != null ? firstName : "") + " "
                            + (lastName != null ? lastName : "")).trim();
                    return new RecipientInfo(id, email, fullName, rs.getString("club_name"));
                },
                userId,
                clubId
        );
        return results.stream().findFirst();
    }
}
