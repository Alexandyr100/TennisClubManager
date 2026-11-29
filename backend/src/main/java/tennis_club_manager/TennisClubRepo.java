package tennis_club_manager;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface TennisClubRepo extends JpaRepository<TennisClub, Long> {
    Optional<TennisClub> findById(UUID clubId);
    Optional<User> getClubUsers(UUID userId);
}
