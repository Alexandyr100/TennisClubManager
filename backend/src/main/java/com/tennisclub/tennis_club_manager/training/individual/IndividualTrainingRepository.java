package com.tennisclub.tennis_club_manager.training.individual;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IndividualTrainingRepository
        extends JpaRepository<IndividualTraining, UUID> {

    Optional<IndividualTraining> findByIdAndClubId(
            UUID id,
            UUID clubId
    );

    @Query(value = """
            SELECT *
            FROM individual_trainings
            WHERE id = :id
              AND club_id = :clubId
            FOR UPDATE
            """, nativeQuery = true)
    Optional<IndividualTraining> findByIdAndClubIdForUpdate(
            @Param("id") UUID id,
            @Param("clubId") UUID clubId
    );

    List<IndividualTraining>
    findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
            UUID clubId,
            LocalDate scheduledDate,
            IndividualTraining.TrainingStatus status
    );

    List<IndividualTraining>
    findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            IndividualTraining.TrainingStatus status
    );

    List<IndividualTraining>
    findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            Collection<IndividualTraining.TrainingStatus> statuses
    );

    List<IndividualTraining>
    findByClubIdAndPlayerIdAndScheduledDateAndStatus(
            UUID clubId,
            UUID playerId,
            LocalDate scheduledDate,
            IndividualTraining.TrainingStatus status
    );

    List<IndividualTraining> findByClubIdAndCoachIdAndStatusInAndScheduledDateGreaterThanEqualOrderByScheduledDateAscStartTimeAsc(
            UUID clubId,
            UUID coachId,
            Collection<IndividualTraining.TrainingStatus> statuses,
            LocalDate fromDate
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
