package tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tennis_club_manager.User;
import tennis_club_manager.UserRepo;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MyIndividualTrainingReservationServiceTest {

    @Mock
    private IndividualTrainingReservationRepository reservationRepository;

    @Mock
    private IndividualTrainingSlotRepository slotRepository;

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private MyIndividualTrainingReservationService service;

    private final UUID clubId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID slotId = UUID.randomUUID();

    @Test
    void shouldReturnPlayerReservationsWithCoachDetails() {

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        User coach = mock(User.class);

        LocalDate date = LocalDate.now().plusDays(3);

        when(reservationRepository.findAllByPlayerAndClub(
                playerId, clubId
        )).thenReturn(List.of(reservation));

        when(slotRepository.findByIdAndClubId(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slot.getId()).thenReturn(slotId);
        when(slot.getCoachId()).thenReturn(coachId);
        when(slot.getScheduledDate()).thenReturn(date);
        when(slot.getStartTime()).thenReturn(LocalTime.of(10, 0));
        when(slot.getEndTime()).thenReturn(LocalTime.of(11, 0));

        when(userRepo.findByIdAndClubId(
                coachId, clubId
        )).thenReturn(Optional.of(coach));

        when(coach.getId()).thenReturn(coachId);
        when(coach.getFirstName()).thenReturn("Ivan");
        when(coach.getLastName()).thenReturn("Petrov");

        List<MyIndividualTrainingReservationResponse> result =
                service.getMyReservations(clubId, playerId);

        assertEquals(1, result.size());

        MyIndividualTrainingReservationResponse response =
                result.getFirst();

        assertEquals(slotId, response.slotId());
        assertEquals(coachId, response.coachId());
        assertEquals("Ivan", response.coachFirstName());
        assertEquals("Petrov", response.coachLastName());
        assertEquals(date, response.scheduledDate());
        assertEquals(LocalTime.of(10, 0), response.startTime());
        assertEquals(LocalTime.of(11, 0), response.endTime());

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                response.status()
        );

        assertNotNull(response.bookedAt());
        assertNull(response.cancelledAt());

        verify(reservationRepository)
                .findAllByPlayerAndClub(playerId, clubId);

        verify(slotRepository)
                .findByIdAndClubId(slotId, clubId);

        verify(userRepo)
                .findByIdAndClubId(coachId, clubId);
    }

    @Test
    void shouldReturnCancelledReservations() {

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        reservation.cancel();

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        User coach = mock(User.class);

        when(reservationRepository.findAllByPlayerAndClub(
                playerId, clubId
        )).thenReturn(List.of(reservation));

        when(slotRepository.findByIdAndClubId(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slot.getId()).thenReturn(slotId);
        when(slot.getCoachId()).thenReturn(coachId);
        when(slot.getScheduledDate())
                .thenReturn(LocalDate.now().minusDays(2));
        when(slot.getStartTime())
                .thenReturn(LocalTime.of(9, 0));
        when(slot.getEndTime())
                .thenReturn(LocalTime.of(10, 0));

        when(userRepo.findByIdAndClubId(
                coachId, clubId
        )).thenReturn(Optional.of(coach));

        when(coach.getId()).thenReturn(coachId);
        when(coach.getFirstName()).thenReturn("Maria");
        when(coach.getLastName()).thenReturn("Ivanova");

        List<MyIndividualTrainingReservationResponse> result =
                service.getMyReservations(clubId, playerId);

        assertEquals(1, result.size());

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.cancelled,
                result.getFirst().status()
        );

        assertNotNull(result.getFirst().cancelledAt());
    }

    @Test
    void shouldReturnEmptyListWhenNoReservationsExist() {

        when(reservationRepository.findAllByPlayerAndClub(
                playerId, clubId
        )).thenReturn(List.of());

        List<MyIndividualTrainingReservationResponse> result =
                service.getMyReservations(clubId, playerId);

        assertTrue(result.isEmpty());

        verifyNoInteractions(slotRepository, userRepo);
    }

    @Test
    void shouldRejectReservationWhenSlotIsNotInClub() {

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        when(reservationRepository.findAllByPlayerAndClub(
                playerId, clubId
        )).thenReturn(List.of(reservation));

        when(slotRepository.findByIdAndClubId(
                slotId, clubId
        )).thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.getMyReservations(clubId, playerId)
        );

        assertEquals(
                "Training slot not found",
                exception.getMessage()
        );

        verifyNoInteractions(userRepo);
    }

    @Test
    void shouldRejectReservationWhenCoachIsNotInClub() {

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(slotId, playerId);

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        when(reservationRepository.findAllByPlayerAndClub(
                playerId, clubId
        )).thenReturn(List.of(reservation));

        when(slotRepository.findByIdAndClubId(
                slotId, clubId
        )).thenReturn(Optional.of(slot));

        when(slot.getCoachId()).thenReturn(coachId);

        when(userRepo.findByIdAndClubId(
                coachId, clubId
        )).thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.getMyReservations(clubId, playerId)
        );

        assertEquals(
                "Coach not found",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectMissingClubId() {

        assertThrows(
                NullPointerException.class,
                () -> service.getMyReservations(null, playerId)
        );

        verifyNoInteractions(
                reservationRepository,
                slotRepository,
                userRepo
        );
    }

    @Test
    void shouldRejectMissingPlayerId() {

        assertThrows(
                NullPointerException.class,
                () -> service.getMyReservations(clubId, null)
        );

        verifyNoInteractions(
                reservationRepository,
                slotRepository,
                userRepo
        );
    }
}

