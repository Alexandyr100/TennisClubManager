package com.tennisclub.tennis_club_manager.match;

import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import com.tennisclub.tennis_club_manager.CustomUserDetails;

@Component
public class CurrentSessionUserProvider {

    public record SessionUser(UUID userId, UUID clubId, String role) {
    }

    public SessionUser requireAuthenticatedUser(HttpSession session) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof CustomUserDetails principal) {
            UUID userId = principal.getUserId();
            UUID clubId = principal.getClubId();
            String role = (principal.getRole() != null) ? principal.getRole().name() : null;

            if (userId != null && clubId != null && role != null && !role.isBlank()) {
                return new SessionUser(userId, clubId, role);
            }
        }

        if (session == null) {
            throw new MatchException(HttpStatus.UNAUTHORIZED, "Необходим е вход в системата.");
        }

        UUID userId = parseUuid(session.getAttribute("userId"));
        UUID clubId = parseUuid(session.getAttribute("clubId"));
        Object roleAttr = session.getAttribute("role");
        String role = (roleAttr != null) ? roleAttr.toString().trim() : null;

        if (userId == null || clubId == null || role == null || role.isBlank()) {
            throw new MatchException(HttpStatus.UNAUTHORIZED, "Невалидна или изтекла потребителска сесия.");
        }

        return new SessionUser(userId, clubId, role);
    }

    private UUID parseUuid(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof UUID uuid) {
            return uuid;
        }
        try {
            return UUID.fromString(value.toString());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}