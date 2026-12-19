
package tennis_club_manager.training.individual;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IndividualTrainingSlotRepository
        extends JpaRepository<IndividualTrainingSlot, UUID> {

    Optional<IndividualTrainingSlot> findByIdAndClubId(
            UUID slotId,
            UUID clubId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM IndividualTrainingSlot s
            WHERE s.id = :slotId
              AND s.clubId = :clubId
            """)
    Optional<IndividualTrainingSlot> findByIdAndClubIdForUpdate(
            @Param("slotId") UUID slotId,
            @Param("clubId") UUID clubId
    );

    List<IndividualTrainingSlot>
    findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            IndividualTrainingSlot.SlotStatus status
    );

    List<IndividualTrainingSlot>
    findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            List<IndividualTrainingSlot.SlotStatus> statuses
    );

    List<IndividualTrainingSlot>
    findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
            UUID clubId,
            LocalDate scheduledDate,
            IndividualTrainingSlot.SlotStatus status
    );
    List<IndividualTrainingSlot>
    findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
            UUID clubId,
            UUID coachId
    );
}
