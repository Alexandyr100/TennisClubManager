package com.tennisclub.tennis_club_manager;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TennisClubRepo extends JpaRepository<TennisClub, UUID> {
}
