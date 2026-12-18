package com.tennisclub.tennis_club_manager;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ClubSecurityService {

    public CustomUserDetails currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return user;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Моля, влезте в профила си.");
    }

    public UUID currentUserId() {
        return currentUser().getUserId();
    }

    public UUID currentClubId() {
        return currentUser().getClubId();
    }

    public Role currentRole() {
        return currentUser().getRole();
    }

    public boolean hasRole(Role role) {
        return currentRole() == role;
    }

    public void requireRole(Role role) {
        if (!hasRole(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нямате права за това действие.");
        }
    }

    public void requireSameClub(UUID recordClubId) {
        if (recordClubId == null || !recordClubId.equals(currentClubId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Записът не е намерен.");
        }
    }
}
