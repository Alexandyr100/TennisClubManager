package com.tennisclub.tennis_club_manager;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepo userRepo;
    private final TennisClubRepo clubRepo;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public User registerUser(UserRegistrationDto dto) {
        String email = dto.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepo.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
        }

        TennisClub club = clubRepo.findById(dto.getClubId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Club not found"));

        OffsetDateTime now = OffsetDateTime.now();

        User user = User.builder()
                .firstName(dto.getFirstName().trim())
                .lastName(dto.getLastName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(dto.getPassword()))
                .role(Role.player)
                .club(club)
                .eloRating(1000)
                .privacyConsentAt(now)
                .createdAt(now)
                .build();

        return userRepo.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> getUsersByClub(UUID clubId) {
        return userRepo.findByClubId(clubId);
    }

    @Override
    @Transactional(readOnly = true)
    public User getUserInClub(UUID userId, UUID clubId) {
        return userRepo.findByIdAndClubId(userId, clubId)
                .orElseThrow(() -> new AccessDeniedException("User does not belong to your club"));
    }

    @Override
    @Transactional
    public User updateUserRole(UUID adminClubId, UUID targetUserId, Role newRole) {
        User target = getUserInClub(targetUserId, adminClubId);
        target.setRole(newRole);
        return userRepo.save(target);
    }
}

