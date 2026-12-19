package tennis_club_manager.training.individual;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tennis_club_manager.User;
import tennis_club_manager.UserRepo;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class CoachScheduleService {

    private final IndividualTrainingSlotRepository slotRepository;
    private final IndividualTrainingReservationRepository reservationRepository;
    private final UserRepo userRepo;

    public CoachScheduleService(
            IndividualTrainingSlotRepository slotRepository,
            IndividualTrainingReservationRepository reservationRepository,
            UserRepo userRepo
    ) {
        this.slotRepository = slotRepository;
        this.reservationRepository = reservationRepository;
        this.userRepo = userRepo;
    }

    @Transactional(readOnly = true)
    public List<CoachScheduleResponse> getMySchedule(
            UUID clubId,
            UUID coachId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);

        List<IndividualTrainingSlot> slots =
                slotRepository
                        .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                                clubId,
                                coachId
                        );

        return slots.stream()
                .map(slot -> {

                    if (slot.getStatus()
                            != IndividualTrainingSlot.SlotStatus.booked) {

                        return CoachScheduleResponse.from(
                                slot,
                                null,
                                null
                        );
                    }

                    IndividualTrainingReservation reservation =
                            reservationRepository
                                    .findBySlotIdAndStatus(
                                            slot.getId(),
                                            IndividualTrainingReservation
                                                    .ReservationStatus.booked
                                    )
                                    .orElseThrow(() ->
                                            new IllegalStateException(
                                                    "Active reservation not found for booked slot"
                                            )
                                    );

                    User player = userRepo.findByIdAndClubId(
                            reservation.getPlayerId(),
                            clubId
                    ).orElseThrow(() ->
                            new IllegalStateException(
                                    "Player not found in club"
                            )
                    );

                    return CoachScheduleResponse.from(
                            slot,
                            reservation,
                            player
                    );
                })
                .toList();
    }
}
