package tennis_club_manager.training.individual;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tennis_club_manager.User;
import tennis_club_manager.UserRepo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoachScheduleServiceTest {

    @Mock
    private IndividualTrainingSlotRepository slotRepository;

    @Mock
    private IndividualTrainingReservationRepository reservationRepository;

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private CoachScheduleService service;

    private final UUID clubId = UUID.randomUUID();
    private final UUID coachId = UUID.randomUUID();
    private final UUID slotId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();

    private IndividualTrainingSlot createMockSlot(
            IndividualTrainingSlot.SlotStatus status
    ) {
        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        when(slot.getId()).thenReturn(slotId);
        when(slot.getStatus()).thenReturn(status);

        when(slot.getScheduledDate())
                .thenReturn(LocalDate.now().plusDays(3));

        when(slot.getStartTime())
                .thenReturn(LocalTime.of(10, 0));

        when(slot.getEndTime())
                .thenReturn(LocalTime.of(11, 0));

        return slot;
    }

    @Test
    void shouldReturnAvailableSlotWithoutReservation() {

        IndividualTrainingSlot slot =
                createMockSlot(
                        IndividualTrainingSlot.SlotStatus.available
                );

        when(slotRepository
                .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                        clubId, coachId
                ))
                .thenReturn(List.of(slot));

        List<CoachScheduleResponse> result =
                service.getMySchedule(clubId, coachId);

        assertEquals(1, result.size());

        CoachScheduleResponse response = result.getFirst();

        assertEquals(slotId, response.slotId());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.available,
                response.slotStatus()
        );

        assertNull(response.reservationId());
        assertNull(response.playerId());
        assertNull(response.playerFirstName());
        assertNull(response.playerLastName());
        assertNull(response.reservationStatus());

        verifyNoInteractions(
                reservationRepository,
                userRepo
        );
    }

    @Test
    void shouldReturnBookedSlotWithPlayerDetails() {

        IndividualTrainingSlot slot =
                createMockSlot(
                        IndividualTrainingSlot.SlotStatus.booked
                );

        IndividualTrainingReservation reservation =
                mock(IndividualTrainingReservation.class);

        User player = mock(User.class);

        UUID reservationId = UUID.randomUUID();
        LocalDateTime bookedAt = LocalDateTime.now();

        when(slotRepository
                .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                        clubId, coachId
                ))
                .thenReturn(List.of(slot));

        when(reservationRepository.findBySlotIdAndStatus(
                slotId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(Optional.of(reservation));

        when(reservation.getId()).thenReturn(reservationId);
        when(reservation.getPlayerId()).thenReturn(playerId);

        when(reservation.getStatus()).thenReturn(
                IndividualTrainingReservation.ReservationStatus.booked
        );

        when(reservation.getBookedAt()).thenReturn(bookedAt);

        when(userRepo.findByIdAndClubId(
                playerId, clubId
        )).thenReturn(Optional.of(player));

        when(player.getId()).thenReturn(playerId);
        when(player.getFirstName()).thenReturn("Maria");
        when(player.getLastName()).thenReturn("Ivanova");

        List<CoachScheduleResponse> result =
                service.getMySchedule(clubId, coachId);

        assertEquals(1, result.size());

        CoachScheduleResponse response = result.getFirst();

        assertEquals(slotId, response.slotId());
        assertEquals(reservationId, response.reservationId());
        assertEquals(playerId, response.playerId());

        assertEquals("Maria", response.playerFirstName());
        assertEquals("Ivanova", response.playerLastName());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.booked,
                response.slotStatus()
        );

        assertEquals(
                IndividualTrainingReservation.ReservationStatus.booked,
                response.reservationStatus()
        );

        assertEquals(bookedAt, response.bookedAt());

        verify(userRepo).findByIdAndClubId(playerId, clubId);
    }

    @Test
    void shouldReturnCancelledSlotWithoutPlayerDetails() {

        IndividualTrainingSlot slot =
                createMockSlot(
                        IndividualTrainingSlot.SlotStatus.cancelled
                );

        when(slotRepository
                .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                        clubId, coachId
                ))
                .thenReturn(List.of(slot));

        List<CoachScheduleResponse> result =
                service.getMySchedule(clubId, coachId);

        assertEquals(1, result.size());

        assertEquals(
                IndividualTrainingSlot.SlotStatus.cancelled,
                result.getFirst().slotStatus()
        );

        assertNull(result.getFirst().reservationId());
        assertNull(result.getFirst().playerId());

        verifyNoInteractions(
                reservationRepository,
                userRepo
        );
    }

    @Test
    void shouldReturnEmptyScheduleWhenNoSlotsExist() {

        when(slotRepository
                .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                        clubId, coachId
                ))
                .thenReturn(List.of());

        List<CoachScheduleResponse> result =
                service.getMySchedule(clubId, coachId);

        assertTrue(result.isEmpty());

        verifyNoInteractions(
                reservationRepository,
                userRepo
        );
    }

    @Test
    void shouldRejectBookedSlotWithoutActiveReservation() {

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        when(slot.getStatus()).thenReturn(
                IndividualTrainingSlot.SlotStatus.booked
        );

        when(slot.getId()).thenReturn(slotId);

        when(slotRepository
                .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                        clubId, coachId
                ))
                .thenReturn(List.of(slot));

        when(reservationRepository.findBySlotIdAndStatus(
                slotId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.getMySchedule(clubId, coachId)
        );

        assertEquals(
                "Active reservation not found for booked slot",
                exception.getMessage()
        );

        verifyNoInteractions(userRepo);
    }

    @Test
    void shouldRejectBookedSlotWhenPlayerNotInClub() {

        IndividualTrainingSlot slot =
                mock(IndividualTrainingSlot.class);

        IndividualTrainingReservation reservation =
                mock(IndividualTrainingReservation.class);

        when(slot.getStatus()).thenReturn(
                IndividualTrainingSlot.SlotStatus.booked
        );

        when(slot.getId()).thenReturn(slotId);

        when(slotRepository
                .findByClubIdAndCoachIdOrderByScheduledDateAscStartTimeAsc(
                        clubId, coachId
                ))
                .thenReturn(List.of(slot));

        when(reservationRepository.findBySlotIdAndStatus(
                slotId,
                IndividualTrainingReservation.ReservationStatus.booked
        )).thenReturn(Optional.of(reservation));

        when(reservation.getPlayerId()).thenReturn(playerId);

        when(userRepo.findByIdAndClubId(
                playerId, clubId
        )).thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.getMySchedule(clubId, coachId)
        );

        assertEquals(
                "Player not found in club",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectMissingClubId() {

        assertThrows(
                NullPointerException.class,
                () -> service.getMySchedule(null, coachId)
        );

        verifyNoInteractions(
                slotRepository,
                reservationRepository,
                userRepo
        );
    }

    @Test
    void shouldRejectMissingCoachId() {

        assertThrows(
                NullPointerException.class,
                () -> service.getMySchedule(clubId, null)
        );

        verifyNoInteractions(
                slotRepository,
                reservationRepository,
                userRepo
        );
    }
}
