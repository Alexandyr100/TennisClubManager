package tennis_club_manager.training.individual;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tennis_club_manager.User;
import tennis_club_manager.UserRepo;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class MyIndividualTrainingReservationService {

    private final IndividualTrainingReservationRepository reservationRepository;
    private final IndividualTrainingSlotRepository slotRepository;
    private final UserRepo userRepo;

    public MyIndividualTrainingReservationService(
            IndividualTrainingReservationRepository reservationRepository,
            IndividualTrainingSlotRepository slotRepository,
            UserRepo userRepo
    ) {
        this.reservationRepository = reservationRepository;
        this.slotRepository = slotRepository;
        this.userRepo = userRepo;
    }

    @Transactional(readOnly = true)
    public List<MyIndividualTrainingReservationResponse> getMyReservations(
            UUID clubId,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(playerId);

        List<IndividualTrainingReservation> reservations =
                reservationRepository.findAllByPlayerAndClub(
                        playerId,
                        clubId
                );

        return reservations.stream()
                .map(reservation -> {

                    IndividualTrainingSlot slot =
                            slotRepository.findByIdAndClubId(
                                    reservation.getSlotId(),
                                    clubId
                            ).orElseThrow(() ->
                                    new IllegalStateException(
                                            "Training slot not found"
                                    )
                            );

                    User coach = userRepo.findByIdAndClubId(
                            slot.getCoachId(),
                            clubId
                    ).orElseThrow(() ->
                            new IllegalStateException(
                                    "Coach not found"
                            )
                    );

                    return MyIndividualTrainingReservationResponse.from(
                            reservation,
                            slot,
                            coach
                    );
                })
                .toList();
    }
}
