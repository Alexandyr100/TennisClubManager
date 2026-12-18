package com.tennisclub.tennis_club_manager;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.tennisclub.tennis_club_manager.club.ClubService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Collects the data of the logged-in user. Plain SQL, so it does not depend on the entities of the
 * match and training modules. Every query is limited to the club and the user from the session.
 * The password hash and the e-mails of other users are never included.
 */
@Service
@RequiredArgsConstructor
public class UserDataExportService {

    private static final String MATCHES = """
            SELECT m.id, m.scheduled_date::text AS "scheduledDate", m.scheduled_time::text AS "scheduledTime",
                   m.level, m.status::text AS status, m.score, m.winner_id AS "winnerId",
                   c.first_name || ' ' || c.last_name AS creator,
                   o.first_name || ' ' || o.last_name AS opponent
            FROM matches m
            JOIN users c ON c.id = m.creator_id
            LEFT JOIN users o ON o.id = m.opponent_id
            WHERE m.club_id = ? AND ? IN (m.creator_id, m.opponent_id)
            """;

    private static final String GROUP_TRAININGS = """
            SELECT t.id AS "trainingId", t.scheduled_date::text AS "scheduledDate",
                   t.start_time::text AS "startTime", t.end_time::text AS "endTime", t.level,
                   t.status::text AS "trainingStatus", e.status::text AS "enrollmentStatus",
                   e.queue_position AS "queuePosition", e.enrolled_at::text AS "enrolledAt"
            FROM group_enrollments e
            JOIN group_trainings t ON t.id = e.group_training_id
            WHERE t.club_id = ? AND e.player_id = ?
            """;

    private static final String INDIVIDUAL_TRAININGS = """
            SELECT s.id AS "slotId", s.scheduled_date::text AS "scheduledDate",
                   s.start_time::text AS "startTime", s.end_time::text AS "endTime",
                   r.status AS "reservationStatus", r.booked_at::text AS "bookedAt",
                   r.cancelled_at::text AS "cancelledAt",
                   u.first_name || ' ' || u.last_name AS coach
            FROM individual_training_reservations r
            JOIN individual_training_slots s ON s.id = r.slot_id
            JOIN users u ON u.id = s.coach_id
            WHERE s.club_id = ? AND r.player_id = ?
            """;

    // Dates and times in the database are Bulgarian local time, whatever the server's time zone
    private static final String NOW = "(now() AT TIME ZONE 'Europe/Sofia')";

    private static final String UPCOMING_MATCHES =
            " AND m.status IN ('open', 'accepted') AND m.scheduled_date + m.scheduled_time >= " + NOW;
    private static final String UPCOMING_GROUP_TRAININGS =
            " AND t.status = 'scheduled' AND e.status IN ('main', 'reserve')"
                    + " AND t.scheduled_date + t.start_time >= " + NOW;
    private static final String UPCOMING_INDIVIDUAL_TRAININGS =
            " AND r.status = 'booked' AND s.scheduled_date + s.start_time >= " + NOW;

    private final UserService userService;
    private final ClubService clubService;
    private final JdbcTemplate jdbc;

    public Map<String, Object> profile(CustomUserDetails current) {
        Map<String, Object> result = personalData(current);
        result.put("upcomingMatches", query(MATCHES + UPCOMING_MATCHES, current));
        result.put("upcomingGroupTrainings", query(GROUP_TRAININGS + UPCOMING_GROUP_TRAININGS, current));
        result.put("upcomingIndividualTrainings",
                query(INDIVIDUAL_TRAININGS + UPCOMING_INDIVIDUAL_TRAININGS, current));
        return result;
    }

    public Map<String, Object> export(CustomUserDetails current) {
        Map<String, Object> result = personalData(current);
        result.put("matches", query(MATCHES, current));
        result.put("groupTrainings", query(GROUP_TRAININGS, current));
        result.put("individualTrainings", query(INDIVIDUAL_TRAININGS, current));
        return result;
    }

    private Map<String, Object> personalData(CustomUserDetails current) {
        User user = userService.getUserInClub(current.getUserId(), current.getClubId());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("firstName", user.getFirstName());
        data.put("lastName", user.getLastName());
        data.put("email", user.getEmail());
        data.put("phone", user.getPhone());
        data.put("role", user.getRole());
        data.put("eloRating", user.getEloRating());
        data.put("privacyConsentAt", user.getPrivacyConsentAt().toString());
        data.put("createdAt", user.getCreatedAt().toString());
        data.put("club", clubService.getClubById(current.getClubId()));
        return data;
    }

    private List<Map<String, Object>> query(String sql, CustomUserDetails current) {
        return jdbc.queryForList(sql, current.getClubId(), current.getUserId());
    }
}
