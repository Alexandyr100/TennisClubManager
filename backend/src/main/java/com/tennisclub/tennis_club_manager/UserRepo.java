package com.tennisclub.tennis_club_manager;

import org.springframework.data.jpa.repository.JpaRepository;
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

    @Query(value = """
            SELECT * FROM users
            WHERE id IN (:ids) AND club_id = :clubId
            ORDER BY id ASC
            FOR UPDATE
            """, nativeQuery = true)
    List<User> findByIdsAndClubIdForUpdate(@Param("ids") List<UUID> ids, @Param("clubId") UUID clubId);
}