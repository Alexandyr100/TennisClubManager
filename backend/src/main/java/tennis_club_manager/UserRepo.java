package tennis_club_manager;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id IN :ids AND u.club.id = :clubId ORDER BY u.id ASC")
    List<User> findByIdsAndClubIdForUpdate(@Param("ids") List<UUID> ids, @Param("clubId") UUID clubId);
}