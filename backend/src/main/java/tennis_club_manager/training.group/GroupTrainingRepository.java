
package tennis_club_manager.training.group;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GroupTrainingRepository
        extends JpaRepository<GroupTraining, UUID> {

    // Намиране на тренировка по ID и клуб
    Optional<GroupTraining> findByIdAndClubId(
            UUID id,
            UUID clubId
    );

    // Всички тренировки за даден клуб, дата и статус
    List<GroupTraining>
    findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
            UUID clubId,
            LocalDate scheduledDate,
            GroupTraining.TrainingStatus status
    );

    // Тренировки на даден треньор за конкретна дата
    List<GroupTraining>
    findByClubIdAndCoachIdAndScheduledDateAndStatus(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            GroupTraining.TrainingStatus status
    );

    // Заключване на тренировката при записване
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT t
            FROM GroupTraining t
            WHERE t.id = :id
              AND t.clubId = :clubId
            """)
    Optional<GroupTraining> findByIdAndClubIdForUpdate(
            @Param("id") UUID id,
            @Param("clubId") UUID clubId
    );
}

