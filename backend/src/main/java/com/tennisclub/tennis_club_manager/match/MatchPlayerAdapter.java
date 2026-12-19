package com.tennisclub.tennis_club_manager.match;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.tennisclub.tennis_club_manager.Role;
import com.tennisclub.tennis_club_manager.User;
import com.tennisclub.tennis_club_manager.UserRepo;

@Component
public class MatchPlayerAdapter implements MatchPlayerPort {

    private final UserRepo userRepo;

    public MatchPlayerAdapter(UserRepo userRepo) {
        this.userRepo = userRepo;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlayerSummary> findByIdAndClubId(UUID playerId, UUID clubId) {
        return userRepo.findByIdAndClubId(playerId, clubId)
                .map(this::toSummary);
    }

    @Override
    @Transactional
    public List<PlayerSummary> findByIdsAndClubIdForUpdate(List<UUID> playerIds, UUID clubId) {
        return userRepo.findByIdsAndClubIdForUpdate(playerIds, clubId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlayerSummary> findPlayersByClubIdOrderByEloDesc(UUID clubId) {
        return userRepo.findByClubId(clubId).stream()
                .filter(user -> user.getRole() == Role.player)
                .sorted(Comparator.comparingInt(this::safeElo).reversed())
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional
    public void updateEloRating(UUID playerId, UUID clubId, int newEloRating) {
        User user = userRepo.findByIdAndClubId(playerId, clubId)
                .orElseThrow(() -> MatchException.notFound("Player not found in this club."));
        user.setEloRating(newEloRating);
        userRepo.save(user);
    }

    private PlayerSummary toSummary(User user) {
        String roleName = (user.getRole() != null) ? user.getRole().name() : Role.player.name();
        return new PlayerSummary(
                user.getId(),
                user.getClub().getId(),
                user.getFirstName(),
                user.getLastName(),
                roleName,
                safeElo(user)
        );
    }

    private int safeElo(User user) {
        return (user.getEloRating() != null) ? user.getEloRating() : 1000;
    }
}