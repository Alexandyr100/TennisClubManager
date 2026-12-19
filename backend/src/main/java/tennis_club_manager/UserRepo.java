package tennis_club_manager;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepo extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByClubId(UUID clubId);

    Optional<User> findByIdAndClubId(UUID id, UUID clubId);

    List<User> findByClub_IdAndRoleOrderByLastNameAscFirstNameAsc(
            UUID clubId,
            Role role
    );

}
