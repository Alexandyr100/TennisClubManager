package com.tennisclub.tennis_club_manager.club;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import com.tennisclub.tennis_club_manager.geocoding.GeoCoordinates;
import com.tennisclub.tennis_club_manager.geocoding.GeocodingService;

class ClubServiceTest {

    private ClubRepository clubRepository;
    private GeocodingService geocodingService;
    private ClubService clubService;

    @BeforeEach
    void setUp() {
        clubRepository = mock(ClubRepository.class);
        geocodingService = mock(GeocodingService.class);
        clubService = new ClubService(clubRepository, geocodingService);
    }

    @Test
    void getAllClubsReturnsOrderedDtos() {
        Club club = new Club("ТК София", "бул. България 10", 42.67, 23.30);
        UUID id = UUID.randomUUID();
        club.setId(id);
        when(clubRepository.findAllByOrderByNameAsc()).thenReturn(List.of(club));

        List<ClubDto> result = clubService.getAllClubs();

        assertEquals(1, result.size());
        assertEquals(id, result.get(0).id());
        assertEquals("ТК София", result.get(0).name());
        assertEquals(42.67, result.get(0).latitude());
        assertEquals(23.30, result.get(0).longitude());
    }

    @Test
    void updateClubLocationUsesManualCoordinatesWithoutCallingGeocoding() {
        UUID clubId = UUID.randomUUID();
        Club club = new Club("ТК София", "Стар адрес", 42.0, 23.0);
        club.setId(clubId);

        when(clubRepository.findById(clubId)).thenReturn(Optional.of(club));
        when(clubRepository.save(any(Club.class))).thenAnswer(inv -> inv.getArgument(0));

        ClubDto updated = clubService.updateClubLocation(
                clubId,
                "admin",
                "ул. Тенис 5, София",
                42.6977,
                23.3219
        );

        assertEquals("ул. Тенис 5, София", updated.address());
        assertEquals(42.6977, updated.latitude());
        assertEquals(23.3219, updated.longitude());
        verify(geocodingService, never()).geocodeAddress(any());
    }

    @Test
    void updateClubLocationGeocodesAddressWhenCoordinatesOmitted() {
        UUID clubId = UUID.randomUUID();
        Club club = new Club("ТК Пловдив", "Стар адрес", null, null);
        club.setId(clubId);

        when(clubRepository.findById(clubId)).thenReturn(Optional.of(club));
        when(geocodingService.geocodeAddress("бул. Марица 12, Пловдив"))
                .thenReturn(Optional.of(new GeoCoordinates(42.15, 24.75)));
        when(clubRepository.save(any(Club.class))).thenAnswer(inv -> inv.getArgument(0));

        ClubDto updated = clubService.updateClubLocation(
                clubId,
                "admin",
                "бул. Марица 12, Пловдив",
                null,
                null
        );

        assertEquals("бул. Марица 12, Пловдив", updated.address());
        assertEquals(42.15, updated.latitude());
        assertEquals(24.75, updated.longitude());
    }

    @Test
    void updateClubLocationKeepsCoordinatesWithoutGeocodingWhenAddressIsUnchanged() {
        UUID clubId = UUID.randomUUID();
        Club club = new Club("ТК Пловдив", "бул. Марица 12, Пловдив", 42.15, 24.75);
        club.setId(clubId);

        when(clubRepository.findById(clubId)).thenReturn(Optional.of(club));
        when(clubRepository.save(any(Club.class))).thenAnswer(inv -> inv.getArgument(0));

        ClubDto updated = clubService.updateClubLocation(
                clubId,
                "admin",
                "  бул. Марица 12, Пловдив  ",
                null,
                null
        );

        assertEquals("бул. Марица 12, Пловдив", updated.address());
        assertEquals(42.15, updated.latitude());
        assertEquals(24.75, updated.longitude());
        verify(geocodingService, never()).geocodeAddress(any());
    }

    @Test
    void updateClubLocationSavesAddressGracefullyWhenGeocodingFails() {
        UUID clubId = UUID.randomUUID();
        Club club = new Club("ТК Пловдив", "Стар адрес", 42.0, 24.0);
        club.setId(clubId);

        when(clubRepository.findById(clubId)).thenReturn(Optional.of(club));
        when(geocodingService.geocodeAddress("Непознат адрес")).thenReturn(Optional.empty());
        when(clubRepository.save(any(Club.class))).thenAnswer(inv -> inv.getArgument(0));

        ClubDto updated = clubService.updateClubLocation(
                clubId,
                "admin",
                "Непознат адрес",
                null,
                null
        );

        assertEquals("Непознат адрес", updated.address());
        assertNull(updated.latitude());
        assertNull(updated.longitude());
    }

    @Test
    void updateClubLocationRejectsNonAdminRole() {
        ClubException ex = assertThrows(
                ClubException.class,
                () -> clubService.updateClubLocation(UUID.randomUUID(), "player", "ул. А 1", 42.0, 23.0)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void updateClubLocationRejectsOutOfRangeCoordinates() {
        UUID clubId = UUID.randomUUID();
        Club club = new Club("ТК София", "Стар адрес", null, null);
        club.setId(clubId);
        when(clubRepository.findById(clubId)).thenReturn(Optional.of(club));

        ClubException ex = assertThrows(
                ClubException.class,
                () -> clubService.updateClubLocation(clubId, "admin", "ул. А 1", 95.0, 23.0)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void updateClubLocationRejectsPartialCoordinates() {
        ClubException ex = assertThrows(
                ClubException.class,
                () -> clubService.updateClubLocation(UUID.randomUUID(), "admin", "ул. А 1", 42.5, null)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}
