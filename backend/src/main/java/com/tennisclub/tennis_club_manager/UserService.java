package com.tennisclub.tennis_club_manager;

import java.util.List;
import java.util.UUID;

public interface UserService {
    User registerUser(UserRegistrationDto registrationDto);
    List<User> getUsersByClub(UUID clubId);
    User getUserInClub(UUID userId, UUID clubId);
    User updateUserRole(UUID adminClubId, UUID targetUserId, Role newRole);
}

