
package tennis_club_manager.training.group;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GroupEnrollmentRepository
        extends JpaRepository<GroupEnrollment, UUID> {

    // Брой участници с определен статус
    long countByGroupTrainingIdAndStatus(
            UUID groupTrainingId,
            GroupEnrollment.EnrollmentStatus status
    );

    // Проверка за съществуващо активно записване
    boolean existsByGroupTrainingIdAndPlayerIdAndStatusIn(
            UUID groupTrainingId,
            UUID playerId,
            Collection<GroupEnrollment.EnrollmentStatus> statuses
    );

    // Намиране на активното записване на играч
    Optional<GroupEnrollment>
    findByGroupTrainingIdAndPlayerIdAndStatusIn(
            UUID groupTrainingId,
            UUID playerId,
            Collection<GroupEnrollment.EnrollmentStatus> statuses
    );

    // Намиране на първата резерва
    Optional<GroupEnrollment>
    findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
            UUID groupTrainingId,
            GroupEnrollment.EnrollmentStatus status
    );

    // Всички резерви по реда на записване
    List<GroupEnrollment>
    findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
            UUID groupTrainingId,
            GroupEnrollment.EnrollmentStatus status
    );

    // Всички активни участници в тренировката
    List<GroupEnrollment>
    findByGroupTrainingIdAndStatusIn(
            UUID groupTrainingId,
            Collection<GroupEnrollment.EnrollmentStatus> statuses
    );
}

