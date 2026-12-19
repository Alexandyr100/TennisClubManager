package com.tennisclub.tennis_club_manager.club;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClubRepository extends JpaRepository<Club, UUID> {

    List<Club> findAllByOrderByNameAsc();
}
