package tennis_club_manager;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/developer")
@PreAuthorize("hasAuthority('ROLE_DEVELOPER')")

public class DevController {

    @GetMapping("/dashboard-data")
    public ResponseEntity<String> getDeveloperToolsData() {
        return ResponseEntity.ok("Welcome to the Developer Control Panel. System diagnostics and configuration tools are active.");
    }
}
