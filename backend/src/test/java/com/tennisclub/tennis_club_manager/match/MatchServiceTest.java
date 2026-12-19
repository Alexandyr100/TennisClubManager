package com.tennisclub.tennis_club_manager.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import com.tennisclub.tennis_club_manager.match.MatchPlayerPort.PlayerSummary;
import com.tennisclub.tennis_club_manager.ranking.EloService;
import com.tennisclub.tennis_club_manager.ranking.PlayerRankingDto;

@ExtendWith(MockitoExtension.class)
class MatchServiceTest {

    @Mock
    private MatchRepository matchRepository;

    @Mock
    private MatchPlayerPort playerPort;

    @Mock
    private MatchNotificationPort notificationPort;

    @Mock
    private ObjectProvider<MatchPlayerPort> playerPortProvider;

    @Mock
    private ObjectProvider<MatchNotificationPort> notificationPortProvider;

    private MatchService matchService;

    private final UUID clubId = UUID.randomUUID();
    private final UUID creatorId = UUID.randomUUID();
    private final UUID opponentId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();
    private final UUID matchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        EloService eloService = new EloService();
        lenient().when(playerPortProvider.getIfAvailable()).thenReturn(playerPort);
        lenient().when(notificationPortProvider.getIfAvailable()).thenReturn(notificationPort);
        matchService = new MatchService(
                matchRepository,
                eloService,
                playerPortProvider,
                notificationPortProvider
        );
    }

    @Test
    void createMatch_CreatesOpenMatchForPlayer() {
        LocalDate date = LocalDate.of(2026, 12, 10);
        LocalTime time = LocalTime.of(18, 0);

        when(matchRepository.save(any(TennisMatch.class))).thenAnswer(inv -> {
            TennisMatch m = inv.getArgument(0);
            ReflectionTestUtils.setField(m, "id", matchId);
            return m;
        });

        MatchDto result = matchService.createMatch(clubId, creatorId, "player", date, time, "Intermediate");

        assertEquals(matchId, result.id());
        assertEquals(MatchStatus.open, result.status());
        assertEquals(creatorId, result.creatorId());
        assertEquals("Intermediate", result.level());
    }

    @Test
    void acceptMatch_TransitionsToAcceptedAndNotifiesBothPlayers() {
        TennisMatch openMatch = buildMatch(MatchStatus.open, null);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(openMatch));
        when(matchRepository.save(any(TennisMatch.class))).thenAnswer(inv -> inv.getArgument(0));

        MatchDto accepted = matchService.acceptMatch(clubId, matchId, opponentId, "player");

        assertEquals(MatchStatus.accepted, accepted.status());
        assertEquals(opponentId, accepted.opponentId());
        verify(notificationPort).scheduleNotification(eq(clubId), eq(creatorId), eq(MatchService.EVENT_MATCH_ACCEPTED), anyMap());
        verify(notificationPort).scheduleNotification(eq(clubId), eq(opponentId), eq(MatchService.EVENT_MATCH_ACCEPTED), anyMap());
    }

    @Test
    void acceptMatch_ThrowsConflictWhenAlreadyAcceptedOrOwnMatch() {
        TennisMatch ownMatch = buildMatch(MatchStatus.open, null);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(ownMatch));

        MatchException ownEx = assertThrows(
                MatchException.class,
                () -> matchService.acceptMatch(clubId, matchId, creatorId, "player")
        );
        assertEquals(HttpStatus.CONFLICT, ownEx.getStatus());

        TennisMatch alreadyAccepted = buildMatch(MatchStatus.accepted, opponentId);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(alreadyAccepted));

        MatchException takenEx = assertThrows(
                MatchException.class,
                () -> matchService.acceptMatch(clubId, matchId, UUID.randomUUID(), "player")
        );
        assertEquals(HttpStatus.CONFLICT, takenEx.getStatus());
    }

    @Test
    void confirmResult_UpdatesEloOnceAndMarksCompleted() {
        TennisMatch pendingMatch = buildMatch(MatchStatus.pending_confirmation, opponentId);
        pendingMatch.setWinnerId(creatorId);
        pendingMatch.setScore("6:4, 6:3");

        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(pendingMatch));
        when(matchRepository.save(any(TennisMatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(playerPort.findByIdAndClubId(creatorId, clubId))
                .thenReturn(Optional.of(new PlayerSummary(creatorId, clubId, "Ivan", "Ivanov", "player", 1000)));
        when(playerPort.findByIdAndClubId(opponentId, clubId))
                .thenReturn(Optional.of(new PlayerSummary(opponentId, clubId, "Petar", "Petrov", "player", 1000)));

        MatchDto confirmed = matchService.confirmResult(clubId, matchId, adminId, "admin");

        assertEquals(MatchStatus.completed, confirmed.status());
        assertEquals(adminId, confirmed.confirmedByAdminId());
        verify(playerPort, times(1)).updateEloRating(creatorId, clubId, 1016);
        verify(playerPort, times(1)).updateEloRating(opponentId, clubId, 984);

        MatchException secondConfirm = assertThrows(
                MatchException.class,
                () -> matchService.confirmResult(clubId, matchId, adminId, "admin")
        );
        assertEquals(HttpStatus.CONFLICT, secondConfirm.getStatus());
        verify(playerPort, times(1)).updateEloRating(creatorId, clubId, 1016);
    }

    @Test
    void cancelMatch_RejectsCompletedMatch() {
        TennisMatch completedMatch = buildMatch(MatchStatus.completed, opponentId);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(completedMatch));

        MatchException ex = assertThrows(
                MatchException.class,
                () -> matchService.cancelMatch(clubId, matchId, creatorId, "player")
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(matchRepository, never()).save(any());
    }

    @Test
    void getClubRankings_ReturnsOrderedListWithoutEmails() {
        when(playerPort.findPlayersByClubIdOrderByEloDesc(clubId)).thenReturn(List.of(
                new PlayerSummary(creatorId, clubId, "Ivan", "Ivanov", "player", 1050),
                new PlayerSummary(opponentId, clubId, "Petar", "Petrov", "player", 980)
        ));

        List<PlayerRankingDto> rankings = matchService.getClubRankings(clubId);

        assertEquals(2, rankings.size());
        assertEquals(1, rankings.get(0).rank());
        assertEquals("Ivan", rankings.get(0).firstName());
        assertEquals(1050, rankings.get(0).eloRating());
        assertNotNull(rankings.get(1));
        assertEquals(2, rankings.get(1).rank());
    }

    @Test
    void updateMatchSchedule_UpdatesDateAndNotifiesBothPlayers() {
        TennisMatch acceptedMatch = buildMatch(MatchStatus.accepted, opponentId);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(acceptedMatch));
        when(matchRepository.save(any(TennisMatch.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDate newDate = LocalDate.of(2026, 12, 15);
        LocalTime newTime = LocalTime.of(19, 30);

        MatchDto updated = matchService.updateMatchSchedule(clubId, matchId, creatorId, newDate, newTime);

        assertEquals(newDate, updated.scheduledDate());
        assertEquals(newTime, updated.scheduledTime());
        verify(notificationPort).scheduleNotification(eq(clubId), eq(creatorId), eq(MatchService.EVENT_MATCH_UPDATED), anyMap());
        verify(notificationPort).scheduleNotification(eq(clubId), eq(opponentId), eq(MatchService.EVENT_MATCH_UPDATED), anyMap());
    }

    @Test
    void submitResult_SetsPendingConfirmationWithoutChangingElo() {
        TennisMatch acceptedMatch = buildMatch(MatchStatus.accepted, opponentId);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(acceptedMatch));
        when(matchRepository.save(any(TennisMatch.class))).thenAnswer(inv -> inv.getArgument(0));

        MatchDto result = matchService.submitResult(clubId, matchId, creatorId, creatorId, "6:4, 6:3");

        assertEquals(MatchStatus.pending_confirmation, result.status());
        assertEquals(creatorId, result.winnerId());
        assertEquals("6:4, 6:3", result.score());
        verify(playerPort, never()).updateEloRating(any(), any(), any(Integer.class));
    }

    @Test
    void submitResult_RejectsInvalidWinnerNotInMatch() {
        TennisMatch acceptedMatch = buildMatch(MatchStatus.accepted, opponentId);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(acceptedMatch));

        UUID outsiderId = UUID.randomUUID();
        MatchException ex = assertThrows(
                MatchException.class,
                () -> matchService.submitResult(clubId, matchId, creatorId, outsiderId, "6:0, 6:0")
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void confirmResult_RejectsMatchNotInPendingConfirmationStatus() {
        TennisMatch acceptedMatch = buildMatch(MatchStatus.accepted, opponentId);
        when(matchRepository.findByIdAndClubIdForUpdate(matchId, clubId)).thenReturn(Optional.of(acceptedMatch));

        MatchException ex = assertThrows(
                MatchException.class,
                () -> matchService.confirmResult(clubId, matchId, adminId, "admin")
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(playerPort, never()).updateEloRating(any(), any(), any(Integer.class));
    }

    @Test
    void acceptMatch_BlocksAccessFromDifferentClub_MultiTenancyIsolation() {
        UUID otherClubId = UUID.randomUUID();
        UUID playerFromOtherClub = UUID.randomUUID();

        when(matchRepository.findByIdAndClubIdForUpdate(matchId, otherClubId)).thenReturn(Optional.empty());

        MatchException ex = assertThrows(
                MatchException.class,
                () -> matchService.acceptMatch(otherClubId, matchId, playerFromOtherClub, "player")
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(matchRepository, never()).save(any());
    }

    private TennisMatch buildMatch(MatchStatus status, UUID opponent) {
        TennisMatch match = new TennisMatch(
                clubId,
                creatorId,
                LocalDate.of(2026, 12, 10),
                LocalTime.of(18, 0),
                "Intermediate"
        );
        ReflectionTestUtils.setField(match, "id", matchId);
        match.setStatus(status);
        match.setOpponentId(opponent);
        return match;
    }
}