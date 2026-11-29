package tennis_club_manager;

import java.util.List;
import java.util.UUID;

public interface UserService {
    User registerUser(UserRegistrationDto registrationDto);
    List<User> getUsersByClub(UUID clubId);
    User getUserById(UUID id);
    void updateUserRole(UUID adminId, UUID targetUserId, Role newRole, Boolean isApproved);
    User loginUser(UserLoginDto loginDto);
}
