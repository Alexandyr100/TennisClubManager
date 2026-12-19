
package tennis_club_manager.training.individual;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IndividualTrainingReservationRepository
        extends JpaRepository<IndividualTrainingReservation, UUID> {

    Optional<IndividualTrainingReservation>
    findBySlotIdAndStatus(
            UUID slotId,
            IndividualTrainingReservation.ReservationStatus status
    );

    Optional<IndividualTrainingReservation>
    findBySlotIdAndPlayerIdAndStatus(
            UUID slotId,
            UUID playerId,
            IndividualTrainingReservation.ReservationStatus status
    );

    boolean existsBySlotIdAndStatus(
            UUID slotId,
            IndividualTrainingReservation.ReservationStatus status
    );

    List<IndividualTrainingReservation>
    findByPlayerIdAndStatus(
            UUID playerId,
            IndividualTrainingReservation.ReservationStatus status
    );

    @Query("""
        SELECT r
        FROM IndividualTrainingReservation r,
             IndividualTrainingSlot s
        WHERE r.slotId = s.id
          AND r.playerId = :playerId
          AND s.clubId = :clubId
        ORDER BY s.scheduledDate DESC,
                 s.startTime DESC,
                 r.bookedAt DESC
        """)
    List<IndividualTrainingReservation> findAllByPlayerAndClub(
            @Param("playerId") UUID playerId,
            @Param("clubId") UUID clubId
    );
}