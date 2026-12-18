package tennis_club_manager.match;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tennis_club_manager.match.CurrentSessionUserProvider.SessionUser;
import tennis_club_manager.ranking.PlayerRankingDto;

@RestController
@RequestMapping("/api")
public class MatchController {

    public record CreateMatchRequest(
            LocalDate scheduledDate,
            LocalTime scheduledTime,
            String level
    ) {
    }

    public record UpdateScheduleRequest(
            LocalDate scheduledDate,
            LocalTime scheduledTime
    ) {
    }

    public record SubmitResultRequest(
            UUID winnerId,
            String score
    ) {
    }

    private final MatchService matchService;
    private final CurrentSessionUserProvider sessionUserProvider;

    public MatchController(
            MatchService matchService,
            CurrentSessionUserProvider sessionUserProvider
    ) {
        this.matchService = matchService;
        this.sessionUserProvider = sessionUserProvider;
    }

    @GetMapping("/matches")
    public ResponseEntity<List<MatchDto>> listMatches(
            @RequestParam(required = false) String status,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        MatchStatus parsedStatus = parseStatus(status);
        return ResponseEntity.ok(matchService.getClubMatches(user.clubId(), parsedStatus));
    }

    @GetMapping("/matches/{matchId}")
    public ResponseEntity<MatchDto> getMatch(
            @PathVariable UUID matchId,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        return ResponseEntity.ok(matchService.getMatchById(user.clubId(), matchId));
    }

    @PostMapping("/matches")
    public ResponseEntity<MatchDto> createMatch(
            @RequestBody CreateMatchRequest request,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        if (request == null) {
            throw MatchException.badRequest("Missing data for creating a match.");
        }
        MatchDto created = matchService.createMatch(
                user.clubId(),
                user.userId(),
                user.role(),
                request.scheduledDate(),
                request.scheduledTime(),
                request.level()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/matches/{matchId}/accept")
    public ResponseEntity<MatchDto> acceptMatch(
            @PathVariable UUID matchId,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        MatchDto accepted = matchService.acceptMatch(
                user.clubId(),
                matchId,
                user.userId(),
                user.role()
        );
        return ResponseEntity.ok(accepted);
    }

    @PatchMapping("/matches/{matchId}/schedule")
    public ResponseEntity<MatchDto> updateSchedule(
            @PathVariable UUID matchId,
            @RequestBody UpdateScheduleRequest request,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        if (request == null) {
            throw MatchException.badRequest("Missing new date and time.");
        }
        MatchDto updated = matchService.updateMatchSchedule(
                user.clubId(),
                matchId,
                user.userId(),
                request.scheduledDate(),
                request.scheduledTime()
        );
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/matches/{matchId}/result")
    public ResponseEntity<MatchDto> submitResult(
            @PathVariable UUID matchId,
            @RequestBody SubmitResultRequest request,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        if (request == null) {
            throw MatchException.badRequest("Missing match result data.");
        }
        MatchDto updated = matchService.submitResult(
                user.clubId(),
                matchId,
                user.userId(),
                request.winnerId(),
                request.score()
        );
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/matches/{matchId}/confirm")
    public ResponseEntity<MatchDto> confirmResult(
            @PathVariable UUID matchId,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        MatchDto confirmed = matchService.confirmResult(
                user.clubId(),
                matchId,
                user.userId(),
                user.role()
        );
        return ResponseEntity.ok(confirmed);
    }

    @PostMapping("/matches/{matchId}/reject")
    public ResponseEntity<MatchDto> rejectResult(
            @PathVariable UUID matchId,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        MatchDto rejected = matchService.rejectResult(
                user.clubId(),
                matchId,
                user.userId(),
                user.role()
        );
        return ResponseEntity.ok(rejected);
    }

    @PostMapping("/matches/{matchId}/cancel")
    public ResponseEntity<MatchDto> cancelMatch(
            @PathVariable UUID matchId,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        MatchDto cancelled = matchService.cancelMatch(
                user.clubId(),
                matchId,
                user.userId(),
                user.role()
        );
        return ResponseEntity.ok(cancelled);
    }

    @GetMapping("/rankings")
    public ResponseEntity<List<PlayerRankingDto>> getRankings(HttpSession session) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        return ResponseEntity.ok(matchService.getClubRankings(user.clubId()));
    }

    @ExceptionHandler(MatchException.class)
    public ResponseEntity<Map<String, String>> handleMatchException(MatchException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error", ex.getMessage()));
    }

    private MatchStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return MatchStatus.valueOf(status.trim().toLowerCase());
        } catch (IllegalArgumentException ex) {
            throw MatchException.badRequest("Invalid match status: " + status);
        }
    }
}