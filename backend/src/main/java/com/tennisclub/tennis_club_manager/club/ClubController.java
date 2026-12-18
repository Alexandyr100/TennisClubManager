package com.tennisclub.tennis_club_manager.club;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.tennisclub.tennis_club_manager.match.CurrentSessionUserProvider;
import com.tennisclub.tennis_club_manager.match.CurrentSessionUserProvider.SessionUser;
import com.tennisclub.tennis_club_manager.match.MatchException;

@RestController
@RequestMapping("/api")
public class ClubController {

    public record UpdateClubLocationRequest(
            String address,
            Double latitude,
            Double longitude
    ) {
    }

    private final ClubService clubService;
    private final CurrentSessionUserProvider sessionUserProvider;

    public ClubController(
            ClubService clubService,
            CurrentSessionUserProvider sessionUserProvider
    ) {
        this.clubService = clubService;
        this.sessionUserProvider = sessionUserProvider;
    }

    @GetMapping("/clubs")
    public ResponseEntity<List<ClubDto>> listClubs() {
        return ResponseEntity.ok(clubService.getAllClubs());
    }

    @GetMapping("/clubs/{clubId}")
    public ResponseEntity<ClubDto> getClub(@PathVariable UUID clubId) {
        return ResponseEntity.ok(clubService.getClubById(clubId));
    }

    @PutMapping("/admin/club/location")
    public ResponseEntity<ClubDto> updateClubLocation(
            @RequestBody(required = false) UpdateClubLocationRequest request,
            HttpSession session
    ) {
        SessionUser user = sessionUserProvider.requireAuthenticatedUser(session);
        if (request == null) {
            throw ClubException.badRequest("Липсват данни за адреса и локацията на клуба.");
        }
        ClubDto updated = clubService.updateClubLocation(
                user.clubId(),
                user.role(),
                request.address(),
                request.latitude(),
                request.longitude()
        );
        return ResponseEntity.ok(updated);
    }

    @ExceptionHandler(ClubException.class)
    public ResponseEntity<Map<String, String>> handleClubException(ClubException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(MatchException.class)
    public ResponseEntity<Map<String, String>> handleAuthException(MatchException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(Map.of("error", ex.getMessage()));
    }
}
