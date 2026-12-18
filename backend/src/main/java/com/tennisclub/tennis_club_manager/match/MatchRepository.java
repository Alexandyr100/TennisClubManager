package com.tennisclub.tennis_club_manager.match;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface MatchRepository extends JpaRepository<TennisMatch, UUID> {

    List<TennisMatch> findByClubIdOrderByScheduledDateAscScheduledTimeAsc(UUID clubId);

    List<TennisMatch> findByClubIdAndStatusOrderByScheduledDateAscScheduledTimeAsc(UUID clubId, MatchStatus status);

    Optional<TennisMatch> findByIdAndClubId(UUID id, UUID clubId);

    @Query(
            value = "SELECT * FROM matches WHERE id = :id AND club_id = :clubId FOR UPDATE",
            nativeQuery = true
    )
    Optional<TennisMatch> findByIdAndClubIdForUpdate(@Param("id") UUID id, @Param("clubId") UUID clubId);
}