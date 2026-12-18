
package com.tennisclub.tennis_club_manager.training.individual;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
}
