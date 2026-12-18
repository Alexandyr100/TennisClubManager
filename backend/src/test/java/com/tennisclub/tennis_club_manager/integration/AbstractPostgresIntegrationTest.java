package com.tennisclub.tennis_club_manager.integration;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainersConfiguration.class)
public abstract class AbstractPostgresIntegrationTest {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                    individual_training_reservations,
                    individual_training_slots,
                    group_enrollments,
                    group_trainings,
                    matches,
                    email_notifications,
                    users,
                    clubs
                RESTART IDENTITY CASCADE
                """);
    }

    protected UUID insertClub(String name) {
        UUID clubId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO clubs (id, name, address)
                VALUES (?, ?, ?)
                """,
                clubId,
                name,
                "Test Address 1"
        );
        return clubId;
    }

    protected UUID insertUser(UUID clubId, String role, String emailPrefix) {
        UUID userId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO users (id, club_id, first_name, last_name, email, password_hash, role)
                VALUES (?, ?, ?, ?, ?, ?, CAST(? AS user_role))
                """,
                userId,
                clubId,
                "First",
                "Last",
                emailPrefix + "-" + userId + "@test.local",
                "$2a$10$hvrWfmRkaYxdSJCRpJGtY.2PvluRlRacfLwr4Z26B1P3ihSiWv9bW",
                role
        );
        return userId;
    }
}
