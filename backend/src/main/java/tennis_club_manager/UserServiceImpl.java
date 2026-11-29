package tennis_club_manager;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.security.authentication.AuthenticationManager;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepo userRepo;
    private final TennisClubRepo tennisClubRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    @Override
    public User registerUser(UserRegistrationDto dto) {
        String email = dto.getEmail().trim().toLowerCase();

        if (userRepo.existsByEmail(email)) {
            throw new RuntimeException("Email is already in use!");
        }

        TennisClub club = tennisClubRepo.findById(dto.getClubId())
                .orElseThrow(() -> new RuntimeException("Tennis club not found with ID: " + dto.getClubId()));

        User user = User.builder()
                .firstName(dto.getFirstName().trim())
                .lastName(dto.getLastName().trim())
                .email(email)
                .password(passwordEncoder.encode(dto.getPassword()))
                .role(Role.ROLE_PLAYER)
                .club(club)
                .eloRating(1000)
                .isApproved(false)
                .build();

        return userRepo.save(user);
    }

    @Override
    public List<User> getUsersByClub(UUID clubId) {
        return userRepo.findByClubId(clubId);
    }

    @Override
    public void updateUserRole(UUID adminId, UUID targetUserId, Role newRole, Boolean isApproved) {
        User admin = userRepo.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));

        User targetUser = userRepo.findById(targetUserId)
                .orElseThrow(() -> new RuntimeException("Target user not found"));

        if (!admin.getClub().getId().equals(targetUser.getClub().getId())) {
            throw new AccessDeniedException("Admins can only manage users within their own club.");
        }

        targetUser.setRole(newRole);
        if (isApproved != null) {
            targetUser.setIsApproved(isApproved);
        }

        userRepo.save(targetUser);
    }

    @Override
    public User loginUser(UserLoginDto dto) {
        String email = dto.getEmail().trim().toLowerCase();
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, dto.getPassword()));
        return userRepo.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User email not found"));

    }

    public List<User> getClubUsers(UUID adminId) {
        User admin = userRepo.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin not found with ID: " + adminId));

        UUID clubId = admin.getClub().getId();
        return userRepo.findByClubId(clubId);
    }

    @Override
    public User getUserById(UUID userId) {
        return userRepo.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));
    }
}
