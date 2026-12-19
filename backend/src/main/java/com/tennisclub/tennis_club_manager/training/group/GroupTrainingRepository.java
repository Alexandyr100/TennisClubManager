
package com.tennisclub.tennis_club_manager.training.group;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GroupTrainingRepository
        extends JpaRepository<GroupTraining, UUID> {

    Optional<GroupTraining> findByIdAndClubId(
            UUID id,
            UUID clubId
    );

    List<GroupTraining>
    findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
            UUID clubId,
            LocalDate scheduledDate,
            GroupTraining.TrainingStatus status
    );

    List<GroupTraining>
    findByClubIdAndCoachIdAndScheduledDateAndStatus(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            GroupTraining.TrainingStatus status
    );

    @Query(value = """
            SELECT *
            FROM group_trainings
            WHERE id = :id
              AND club_id = :clubId
            FOR UPDATE
            """, nativeQuery = true)
    Optional<GroupTraining> findByIdAndClubIdForUpdate(
            @Param("id") UUID id,
            @Param("clubId") UUID clubId
    );

    List<GroupTraining>
    findByClubIdAndScheduledDateBetweenAndStatusOrderByScheduledDateAscStartTimeAsc(
            UUID clubId,
            LocalDate startDate,
            LocalDate endDate,
            GroupTraining.TrainingStatus status
    );

    @Query(value = """
            SELECT CAST(id AS varchar) AS id, first_name || ' ' || last_name AS name
            FROM users
            WHERE club_id = :clubId
              AND id IN (:ids)
            """, nativeQuery = true)
    List<Object[]> findPersonNames(
            @Param("clubId") UUID clubId,
            @Param("ids") Collection<UUID> ids
    );
}
