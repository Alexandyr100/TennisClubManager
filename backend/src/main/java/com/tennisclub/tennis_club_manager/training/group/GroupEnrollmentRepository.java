
package com.tennisclub.tennis_club_manager.training.group;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GroupEnrollmentRepository
        extends JpaRepository<GroupEnrollment, UUID> {

    long countByGroupTrainingIdAndStatus(
            UUID groupTrainingId,
            GroupEnrollment.EnrollmentStatus status
    );

    boolean existsByGroupTrainingIdAndPlayerIdAndStatusIn(
            UUID groupTrainingId,
            UUID playerId,
            Collection<GroupEnrollment.EnrollmentStatus> statuses
    );

    Optional<GroupEnrollment>
    findByGroupTrainingIdAndPlayerIdAndStatusIn(
            UUID groupTrainingId,
            UUID playerId,
            Collection<GroupEnrollment.EnrollmentStatus> statuses
    );

    Optional<GroupEnrollment>
    findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
            UUID groupTrainingId,
            GroupEnrollment.EnrollmentStatus status
    );

    List<GroupEnrollment>
    findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
            UUID groupTrainingId,
            GroupEnrollment.EnrollmentStatus status
    );

    List<GroupEnrollment>
    findByGroupTrainingIdAndStatusIn(
            UUID groupTrainingId,
            Collection<GroupEnrollment.EnrollmentStatus> statuses
    );

    List<GroupEnrollment> findByPlayerIdAndStatus(
            UUID playerId,
            GroupEnrollment.EnrollmentStatus status
    );

}