package com.tennisclub.tennis_club_manager.club;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tennisclub.tennis_club_manager.geocoding.GeoCoordinates;
import com.tennisclub.tennis_club_manager.geocoding.GeocodingService;

@Service
public class ClubService {

    private static final int MAX_ADDRESS_LENGTH = 255;

    private final ClubRepository clubRepository;
    private final GeocodingService geocodingService;

    public ClubService(ClubRepository clubRepository, GeocodingService geocodingService) {
        this.clubRepository = clubRepository;
        this.geocodingService = geocodingService;
    }

    @Transactional(readOnly = true)
    public List<ClubDto> getAllClubs() {
        return clubRepository.findAllByOrderByNameAsc().stream()
                .map(ClubDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ClubDto getClubById(UUID clubId) {
        Club club = clubRepository.findById(clubId)
                .orElseThrow(() -> ClubException.notFound("Клубът не е намерен."));
        return ClubDto.from(club);
    }

    @Transactional
    public ClubDto updateClubLocation(
            UUID clubId,
            String actorRole,
            String address,
            Double latitude,
            Double longitude
    ) {
        if (!isAdmin(actorRole)) {
            throw ClubException.forbidden("Само администратор на клуба може да променя адреса и локацията.");
        }

        if (address == null || address.isBlank()) {
            throw ClubException.badRequest("Адресът на клуба е задължителен.");
        }

        String normalizedAddress = address.trim();
        if (normalizedAddress.length() > MAX_ADDRESS_LENGTH) {
            throw ClubException.badRequest("Адресът не може да надвишава 255 символа.");
        }

        if ((latitude == null) != (longitude == null)) {
            throw ClubException.badRequest("Трябва да се подадат едновременно ширина и дължина.");
        }

        Club club = clubRepository.findById(clubId)
                .orElseThrow(() -> ClubException.notFound("Клубът не е намерен."));

        boolean addressChanged = !normalizedAddress.equals(club.getAddress());
        club.setAddress(normalizedAddress);

        if (latitude != null) {
            GeoCoordinates coords;
            try {
                coords = new GeoCoordinates(latitude, longitude);
            } catch (IllegalArgumentException ex) {
                throw ClubException.badRequest(ex.getMessage());
            }
            club.setLatitude(coords.latitude());
            club.setLongitude(coords.longitude());
        } else if (addressChanged) {
            Optional<GeoCoordinates> geocoded = geocodingService.geocodeAddress(normalizedAddress);
            if (geocoded.isPresent()) {
                club.setLatitude(geocoded.get().latitude());
                club.setLongitude(geocoded.get().longitude());
            } else {
                club.setLatitude(null);
                club.setLongitude(null);
            }
        }

        Club saved = clubRepository.save(club);
        return ClubDto.from(saved);
    }

    private boolean isAdmin(String role) {
        if (role == null) {
            return false;
        }
        String normalized = role.trim();
        return "admin".equalsIgnoreCase(normalized) || "ROLE_ADMIN".equalsIgnoreCase(normalized);
    }
}
