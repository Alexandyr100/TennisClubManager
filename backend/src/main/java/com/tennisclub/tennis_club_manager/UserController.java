package com.tennisclub.tennis_club_manager;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserDataExportService dataService;

    /** Profile, club and upcoming matches and trainings of the logged-in user. */
    @GetMapping
    public Map<String, Object> me(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return dataService.profile(currentUser);
    }

    /** All personal data of the logged-in user as a JSON file. */
    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"my-tennis-data.json\"")
                .body(dataService.export(currentUser));
    }
}
