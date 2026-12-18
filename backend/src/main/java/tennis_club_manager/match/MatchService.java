package tennis_club_manager.match;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tennis_club_manager.match.MatchPlayerPort.PlayerSummary;
import tennis_club_manager.ranking.EloService;
import tennis_club_manager.ranking.PlayerRankingDto;

@Service
public class MatchService {

    public static final String EVENT_MATCH_ACCEPTED = "MATCH_ACCEPTED";
    public static final String EVENT_MATCH_UPDATED = "MATCH_UPDATED";
    public static final String EVENT_MATCH_RESULT_SUBMITTED = "MATCH_RESULT_SUBMITTED";
    public static final String EVENT_MATCH_CONFIRMED = "MATCH_CONFIRMED";
    public static final String EVENT_MATCH_CANCELLED = "MATCH_CANCELLED";

    private final MatchRepository matchRepository;
    private final EloService eloService;
    private final ObjectProvider<MatchPlayerPort> playerPortProvider;
    private final ObjectProvider<MatchNotificationPort> notificationPortProvider;

    public MatchService(
            MatchRepository matchRepository,
            EloService eloService,
            ObjectProvider<MatchPlayerPort> playerPortProvider,
            ObjectProvider<MatchNotificationPort> notificationPortProvider
    ) {
        this.matchRepository = matchRepository;
        this.eloService = eloService;
        this.playerPortProvider = playerPortProvider;
        this.notificationPortProvider = notificationPortProvider;
    }

    @Transactional(readOnly = true)
    public List<MatchDto> getClubMatches(UUID clubId, MatchStatus status) {
        List<TennisMatch> matches = (status == null)
                ? matchRepository.findByClubIdOrderByScheduledDateAscScheduledTimeAsc(clubId)
                : matchRepository.findByClubIdAndStatusOrderByScheduledDateAscScheduledTimeAsc(clubId, status);

        return matches.stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public MatchDto getMatchById(UUID clubId, UUID matchId) {
        TennisMatch match = matchRepository.findByIdAndClubId(matchId, clubId)
                .orElseThrow(() -> MatchException.notFound("Match not found in this club."));
        return toDto(match);
    }

    @Transactional
    public MatchDto createMatch(
            UUID clubId,
            UUID creatorId,
            String role,
            LocalDate scheduledDate,
            LocalTime scheduledTime,
            String level
    ) {
        requirePlayerRole(role);
        validateSchedule(scheduledDate, scheduledTime);
        if (level == null || level.isBlank()) {
            throw MatchException.badRequest("Match level is required.");
        }

        TennisMatch match = new TennisMatch(
                clubId,
                creatorId,
                scheduledDate,
                scheduledTime,
                level.trim()
        );
        TennisMatch saved = matchRepository.save(match);
        return toDto(saved);
    }

    @Transactional
    public MatchDto acceptMatch(UUID clubId, UUID matchId, UUID playerId, String role) {
        requirePlayerRole(role);

        TennisMatch match = lockMatchInClub(matchId, clubId);

        if (match.getStatus() != MatchStatus.open || match.getOpponentId() != null) {
            throw MatchException.conflict("This match is already accepted or not open for joining.");
        }
        if (match.getCreatorId().equals(playerId)) {
            throw MatchException.conflict("You cannot accept your own match invitation.");
        }

        match.setOpponentId(playerId);
        match.setStatus(MatchStatus.accepted);
        TennisMatch saved = matchRepository.save(match);

        notifyUser(clubId, saved.getCreatorId(), EVENT_MATCH_ACCEPTED, buildMatchPayload(saved, "Your match invitation was accepted."));
        notifyUser(clubId, playerId, EVENT_MATCH_ACCEPTED, buildMatchPayload(saved, "You have successfully accepted the match invitation."));

        return toDto(saved);
    }

    @Transactional
    public MatchDto updateMatchSchedule(
            UUID clubId,
            UUID matchId,
            UUID currentUserId,
            LocalDate newDate,
            LocalTime newTime
    ) {
        validateSchedule(newDate, newTime);

        TennisMatch match = lockMatchInClub(matchId, clubId);

        if (!match.getCreatorId().equals(currentUserId)) {
            throw MatchException.forbidden("Only the match creator can change the date and time.");
        }
        if (match.getStatus() != MatchStatus.open && match.getStatus() != MatchStatus.accepted) {
            throw MatchException.conflict("Date and time can only be updated for matches with status open or accepted.");
        }

        match.setScheduledDate(newDate);
        match.setScheduledTime(newTime);
        TennisMatch saved = matchRepository.save(match);

        Map<String, Object> payload = buildMatchPayload(saved, "The match date or time has been updated.");
        notifyUser(clubId, saved.getCreatorId(), EVENT_MATCH_UPDATED, payload);
        if (saved.getOpponentId() != null) {
            notifyUser(clubId, saved.getOpponentId(), EVENT_MATCH_UPDATED, payload);
        }

        return toDto(saved);
    }

    @Transactional
    public MatchDto submitResult(
            UUID clubId,
            UUID matchId,
            UUID currentUserId,
            UUID winnerId,
            String score
    ) {
        if (winnerId == null || score == null || score.isBlank()) {
            throw MatchException.badRequest("Winner and score are required.");
        }

        TennisMatch match = lockMatchInClub(matchId, clubId);

        if (!isParticipant(match, currentUserId)) {
            throw MatchException.forbidden("Only a match participant can submit the result.");
        }
        if (match.getStatus() != MatchStatus.accepted) {
            throw MatchException.conflict("A result can only be submitted for an accepted match.");
        }
        if (!winnerId.equals(match.getCreatorId()) && !winnerId.equals(match.getOpponentId())) {
            throw MatchException.badRequest("The winner must be one of the two match participants.");
        }

        match.setWinnerId(winnerId);
        match.setScore(score.trim());
        match.setStatus(MatchStatus.pending_confirmation);
        TennisMatch saved = matchRepository.save(match);

        Map<String, Object> payload = buildMatchPayload(saved, "A result has been submitted and is pending administrator confirmation.");
        notifyUser(clubId, saved.getCreatorId(), EVENT_MATCH_RESULT_SUBMITTED, payload);
        if (saved.getOpponentId() != null) {
            notifyUser(clubId, saved.getOpponentId(), EVENT_MATCH_RESULT_SUBMITTED, payload);
        }

        return toDto(saved);
    }

    @Transactional
    public MatchDto confirmResult(UUID clubId, UUID matchId, UUID adminId, String role) {
        if (!"admin".equalsIgnoreCase(role)) {
            throw MatchException.forbidden("Only a club administrator can confirm results.");
        }

        TennisMatch match = lockMatchInClub(matchId, clubId);

        if (match.getStatus() != MatchStatus.pending_confirmation || match.getConfirmedByAdminId() != null) {
            throw MatchException.conflict("The match is not pending confirmation or the result has already been confirmed.");
        }
        if (match.getOpponentId() == null || match.getWinnerId() == null) {
            throw MatchException.conflict("Missing opponent or winner for confirmation.");
        }

        MatchPlayerPort playerPort = requirePlayerPort();

        // Lock both player rows in a single ordered query to prevent deadlocks and lost Elo updates
        List<PlayerSummary> lockedPlayers = playerPort.findByIdsAndClubIdForUpdate(
                List.of(match.getCreatorId(), match.getOpponentId()), clubId);

        PlayerSummary creator = lockedPlayers.stream()
                .filter(p -> p.id().equals(match.getCreatorId()))
                .findFirst()
                .orElseThrow(() -> MatchException.notFound("Player not found in the club."));
        PlayerSummary opponent = lockedPlayers.stream()
                .filter(p -> p.id().equals(match.getOpponentId()))
                .findFirst()
                .orElseThrow(() -> MatchException.notFound("Player not found in the club."));

        boolean creatorWon = match.getWinnerId().equals(creator.id());
        double creatorActualScore = creatorWon ? 1.0 : 0.0;
        double opponentActualScore = creatorWon ? 0.0 : 1.0;

        int newCreatorElo = eloService.calculateNewRating(creator.eloRating(), opponent.eloRating(), creatorActualScore);
        int newOpponentElo = eloService.calculateNewRating(opponent.eloRating(), creator.eloRating(), opponentActualScore);

        playerPort.updateEloRating(creator.id(), clubId, newCreatorElo);
        playerPort.updateEloRating(opponent.id(), clubId, newOpponentElo);

        match.setStatus(MatchStatus.completed);
        match.setConfirmedByAdminId(adminId);
        TennisMatch saved = matchRepository.save(match);

        Map<String, Object> payload = buildMatchPayload(saved, "The match result has been confirmed and Elo ratings have been updated.");
        notifyUser(clubId, creator.id(), EVENT_MATCH_CONFIRMED, payload);
        notifyUser(clubId, opponent.id(), EVENT_MATCH_CONFIRMED, payload);

        return toDto(saved);
    }

    @Transactional
    public MatchDto rejectResult(UUID clubId, UUID matchId, UUID adminId, String role) {
        if (!"admin".equalsIgnoreCase(role)) {
            throw MatchException.forbidden("Only a club administrator can reject results.");
        }

        TennisMatch match = lockMatchInClub(matchId, clubId);

        if (match.getStatus() != MatchStatus.pending_confirmation || match.getConfirmedByAdminId() != null) {
            throw MatchException.conflict("The match is not pending confirmation or the result has already been processed.");
        }

        match.setWinnerId(null);
        match.setScore(null);
        match.setStatus(MatchStatus.accepted);
        TennisMatch saved = matchRepository.save(match);

        return toDto(saved);
    }

    @Transactional
    public MatchDto cancelMatch(UUID clubId, UUID matchId, UUID currentUserId, String role) {
        TennisMatch match = lockMatchInClub(matchId, clubId);

        boolean isAdmin = "admin".equalsIgnoreCase(role);
        if (!isAdmin && !isParticipant(match, currentUserId)) {
            throw MatchException.forbidden("Only a match participant or an administrator can cancel it.");
        }
        if (match.getStatus() == MatchStatus.completed
                || match.getStatus() == MatchStatus.cancelled
                || match.getStatus() == MatchStatus.pending_confirmation) {
            throw MatchException.conflict("A completed, cancelled, or result-submitted match cannot be cancelled.");
        }

        match.setStatus(MatchStatus.cancelled);
        TennisMatch saved = matchRepository.save(match);

        Map<String, Object> payload = buildMatchPayload(saved, "The match has been cancelled.");
        notifyUser(clubId, saved.getCreatorId(), EVENT_MATCH_CANCELLED, payload);
        if (saved.getOpponentId() != null) {
            notifyUser(clubId, saved.getOpponentId(), EVENT_MATCH_CANCELLED, payload);
        }

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<PlayerRankingDto> getClubRankings(UUID clubId) {
        MatchPlayerPort playerPort = playerPortProvider.getIfAvailable();
        if (playerPort == null) {
            return List.of();
        }

        List<PlayerSummary> players = playerPort.findPlayersByClubIdOrderByEloDesc(clubId);
        List<PlayerRankingDto> rankings = new ArrayList<>(players.size());
        for (int i = 0; i < players.size(); i++) {
            PlayerSummary p = players.get(i);
            rankings.add(new PlayerRankingDto(
                    i + 1,
                    p.id(),
                    p.firstName(),
                    p.lastName(),
                    p.eloRating()
            ));
        }
        return rankings;
    }

    private TennisMatch lockMatchInClub(UUID matchId, UUID clubId) {
        return matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)
                .orElseThrow(() -> MatchException.notFound("Match not found in this club."));
    }

    private void requirePlayerRole(String role) {
        if (!"player".equalsIgnoreCase(role)) {
            throw MatchException.forbidden("Only a user with the player role can perform this action.");
        }
    }

    private void validateSchedule(LocalDate date, LocalTime time) {
        if (date == null || time == null) {
            throw MatchException.badRequest("Match date and time are required.");
        }
    }

    private boolean isParticipant(TennisMatch match, UUID userId) {
        return match.getCreatorId().equals(userId)
                || (match.getOpponentId() != null && match.getOpponentId().equals(userId));
    }

    private MatchPlayerPort requirePlayerPort() {
        MatchPlayerPort port = playerPortProvider.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("MatchPlayerPort is not configured.");
        }
        return port;
    }

    private void notifyUser(UUID clubId, UUID recipientUserId, String eventType, Map<String, Object> payload) {
        MatchNotificationPort notificationPort = notificationPortProvider.getIfAvailable();
        if (notificationPort != null && recipientUserId != null) {
            notificationPort.scheduleNotification(clubId, recipientUserId, eventType, payload);
        }
    }

    private Map<String, Object> buildMatchPayload(TennisMatch match, String reason) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("matchId", match.getId());
        data.put("clubId", match.getClubId());
        data.put("scheduledDate", match.getScheduledDate().toString());
        data.put("scheduledTime", match.getScheduledTime().toString());
        data.put("level", match.getLevel());
        data.put("status", match.getStatus().name());
        if (match.getScore() != null) {
            data.put("score", match.getScore());
        }
        if (match.getWinnerId() != null) {
            data.put("winnerId", match.getWinnerId());
        }
        data.put("reason", reason);
        return data;
    }

    private MatchDto toDto(TennisMatch match) {
        String creatorName = resolvePlayerName(match.getCreatorId(), match.getClubId());
        String opponentName = resolvePlayerName(match.getOpponentId(), match.getClubId());

        return new MatchDto(
                match.getId(),
                match.getClubId(),
                match.getCreatorId(),
                creatorName,
                match.getOpponentId(),
                opponentName,
                match.getScheduledDate(),
                match.getScheduledTime(),
                match.getLevel(),
                match.getStatus(),
                match.getScore(),
                match.getWinnerId(),
                match.getConfirmedByAdminId(),
                match.getCreatedAt()
        );
    }

    private String resolvePlayerName(UUID playerId, UUID clubId) {
        if (playerId == null) {
            return null;
        }
        MatchPlayerPort playerPort = playerPortProvider.getIfAvailable();
        if (playerPort == null) {
            return null;
        }
        return playerPort.findByIdAndClubId(playerId, clubId)
                .map(PlayerSummary::fullName)
                .orElse(null);
    }
}